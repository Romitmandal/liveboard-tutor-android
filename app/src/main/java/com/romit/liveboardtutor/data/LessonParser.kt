package com.romit.liveboardtutor.data

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

data class PendingAudioAsset(
    val stepId: String,
    val fileName: String,
    val base64Data: String,
)

data class ParsedDrawPayload(
    val lesson: Lesson,
    val startStepIndex: Int?,
    val autoPlay: Boolean?,
    val pendingAudioAssets: List<PendingAudioAsset> = emptyList(),
)

data class ParsedInsertStepPayload(
    val lessonId: String,
    val afterStepIndex: Int?,
    val step: LessonStep,
    val stepJson: JSONObject,
    val autoPlay: Boolean,
    val jumpToStep: Boolean,
    val pendingAudioAsset: PendingAudioAsset? = null,
)

object LessonParser {
    private val INVALID_ID_REGEX = Regex("[^a-zA-Z0-9._-]")

    fun sanitizeLessonId(raw: String?): String {
        val cleaned = raw.orEmpty().trim()
            .replace(INVALID_ID_REGEX, "_")
            .trim('.', '_')
        if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") {
            return "lesson_${System.currentTimeMillis()}"
        }
        return cleaned.take(80)
    }

    fun sanitizeFileName(raw: String?): String? {
        val candidate = raw.orEmpty().trim()
        if (candidate.isEmpty() || candidate.contains('/') || candidate.contains('\\') || candidate.contains("..")) {
            return null
        }
        val cleaned = candidate.replace(INVALID_ID_REGEX, "_").trim('.')
        return cleaned.takeIf { it.isNotEmpty() && it != "." && it != ".." }?.take(120)
    }

    fun resolveAudioFileName(stepId: String, rawAudioFile: String?): String {
        val sanitizedExplicit = sanitizeFileName(rawAudioFile)
        if (sanitizedExplicit != null) return sanitizedExplicit
        val safeStep = sanitizeFileName(stepId) ?: "step_${System.currentTimeMillis()}"
        return if (safeStep.endsWith(".mp3", ignoreCase = true) ||
            safeStep.endsWith(".wav", ignoreCase = true) ||
            safeStep.endsWith(".m4a", ignoreCase = true) ||
            safeStep.endsWith(".ogg", ignoreCase = true)
        ) {
            safeStep
        } else {
            "$safeStep.mp3"
        }
    }

    fun parseDrawPayload(rawJson: String): ParsedDrawPayload {
        val root = JSONObject(rawJson)
        val pendingAudio = ArrayList<PendingAudioAsset>()
        val lesson = parseLessonInternal(root, pendingAudio)
        val startStepIndex = when {
            root.has("startStepIndex") && !root.isNull("startStepIndex") -> root.optInt("startStepIndex", 0)
            root.has("stepIndex") && !root.isNull("stepIndex") -> root.optInt("stepIndex", 0)
            else -> null
        }
        val autoPlay = if (root.has("autoPlay") && !root.isNull("autoPlay")) {
            root.optBoolean("autoPlay", true)
        } else {
            null
        }
        return ParsedDrawPayload(
            lesson = lesson,
            startStepIndex = startStepIndex,
            autoPlay = autoPlay,
            pendingAudioAssets = pendingAudio,
        )
    }

    fun parseInsertStepPayload(rawJson: String): ParsedInsertStepPayload {
        val root = JSONObject(rawJson)
        val rawLessonId = root.optString("lessonId", "").ifBlank {
            throw IllegalArgumentException("Missing required field: lessonId")
        }
        val lessonId = sanitizeLessonId(rawLessonId)
        val stepObj = root.optJSONObject("step")
            ?: throw IllegalArgumentException("Missing required object: step")
        val afterStepIndex = if (root.has("afterStepIndex") && !root.isNull("afterStepIndex")) {
            root.optInt("afterStepIndex", -1)
        } else {
            null
        }
        val autoPlay = root.optBoolean("autoPlay", false)
        val jumpToStep = root.optBoolean("jumpToStep", autoPlay)

        val pendingAudio = ArrayList<PendingAudioAsset>(1)
        val cleanStepJson = JSONObject(stepObj.toString())
        val step = parseStep(stepObj, cleanStepJson, index = 0, pendingAudio = pendingAudio)

        return ParsedInsertStepPayload(
            lessonId = lessonId,
            afterStepIndex = afterStepIndex,
            step = step,
            stepJson = cleanStepJson,
            autoPlay = autoPlay,
            jumpToStep = jumpToStep,
            pendingAudioAsset = pendingAudio.firstOrNull(),
        )
    }

    fun parseLesson(rawJson: String): Lesson = parseLesson(JSONObject(rawJson))

    fun parseLesson(root: JSONObject): Lesson = parseLessonInternal(root, pendingAudio = null)

    private fun parseLessonInternal(
        root: JSONObject,
        pendingAudio: MutableList<PendingAudioAsset>?,
    ): Lesson {
        val rawId = root.optString("lessonId", "").ifBlank {
            root.optString("id", "untitled_lesson")
        }
        val lessonId = sanitizeLessonId(rawId)
        val title = root.optString("title", "").ifBlank { lessonId.replace('_', ' ') }
        val stepsArray = root.optJSONArray("steps") ?: JSONArray()
        val steps = ArrayList<LessonStep>(stepsArray.length())
        val persistedSteps = JSONArray()

        val defaultDwellMs = if (root.has("dwellMs") && !root.isNull("dwellMs")) {
            root.optLong("dwellMs", DEFAULT_DWELL_MS).coerceIn(0L, 10_000L)
        } else {
            DEFAULT_DWELL_MS
        }

        for (i in 0 until stepsArray.length()) {
            val stepObj = stepsArray.optJSONObject(i) ?: continue
            val cleanStepJson = JSONObject(stepObj.toString())
            steps.add(parseStep(stepObj, cleanStepJson, i, pendingAudio, defaultDwellMs))
            persistedSteps.put(cleanStepJson)
        }

        // Persist canonical lesson JSON without bloated audioBase64 payloads
        val persistedObj = JSONObject(root.toString())
        persistedObj.put("lessonId", lessonId)
        persistedObj.put("title", title)
        persistedObj.put("steps", persistedSteps)
        persistedObj.remove("startStepIndex")
        persistedObj.remove("autoPlay")

        val notebookVersion = root.optInt("notebookVersion", 0)
        return Lesson(
            lessonId = lessonId,
            title = title,
            steps = steps,
            rawJson = persistedObj.toString(2),
            notebookVersion = notebookVersion,
        )
    }

    private fun parseStep(
        stepObj: JSONObject,
        cleanStepJson: JSONObject,
        index: Int,
        pendingAudio: MutableList<PendingAudioAsset>?,
        defaultDwellMs: Long = DEFAULT_DWELL_MS,
    ): LessonStep {
        val stepId = stepObj.optString("id", "step_${index + 1}").ifBlank { "step_${index + 1}" }
        val label = stepObj.optString("label", "Step ${index + 1}").ifBlank { "Step ${index + 1}" }
        val narration = stepObj.optString("narration", "")
        var audioFile = stepObj.optStringOrNull("audioFile")
            ?: stepObj.optStringOrNull("audio")
            ?: stepObj.optStringOrNull("audioPath")

        val audioBase64 = stepObj.optStringOrNull("audioBase64")
        if (audioBase64 != null) {
            val targetName = resolveAudioFileName(stepId, audioFile)
            audioFile = targetName
            pendingAudio?.add(
                PendingAudioAsset(
                    stepId = stepId,
                    fileName = targetName,
                    base64Data = audioBase64,
                )
            )
            cleanStepJson.put("audioFile", targetName)
        }
        cleanStepJson.remove("audioBase64")
        cleanStepJson.put("id", stepId)

        val durationMs = when {
            stepObj.has("durationMs") && !stepObj.isNull("durationMs") ->
                stepObj.optLong("durationMs", 0L).takeIf { it > 0L }
            stepObj.has("durationSec") && !stepObj.isNull("durationSec") ->
                (stepObj.optDouble("durationSec", 0.0) * 1000.0).toLong().takeIf { it > 0L }
            else -> null
        }
        val dwellMs = if (stepObj.has("dwellMs") && !stepObj.isNull("dwellMs")) {
            stepObj.optLong("dwellMs", defaultDwellMs).coerceIn(0L, 10_000L)
        } else {
            defaultDwellMs
        }
        val clearPrevious = stepObj.optBoolean("clearPrevious", false)
        val isDoubt = stepObj.optBoolean("isDoubt", false)
        val words = parseWords(stepObj.optJSONArray("words"))

        val elementsArray = stepObj.optJSONArray("elements") ?: JSONArray()
        val elements = ArrayList<BoardElement>(elementsArray.length())
        for (j in 0 until elementsArray.length()) {
            val elObj = elementsArray.optJSONObject(j) ?: continue
            elements.add(parseElement(elObj, j))
        }

        val blocksArray = stepObj.optJSONArray("blocks")
        val blocks: List<NotebookBlock>? = if (blocksArray != null) {
            val parsedBlocks = ArrayList<NotebookBlock>(blocksArray.length())
            for (k in 0 until blocksArray.length()) {
                val bObj = blocksArray.optJSONObject(k) ?: continue
                parsedBlocks.add(parseNotebookBlock(bObj, k))
            }
            parsedBlocks
        } else {
            null
        }

        return LessonStep(
            id = stepId,
            label = label,
            narration = narration,
            audioFile = audioFile,
            durationMs = durationMs,
            dwellMs = dwellMs,
            clearPrevious = clearPrevious,
            isDoubt = isDoubt,
            words = words,
            elements = elements,
            blocks = blocks,
        )
    }

    private fun parseNotebookBlock(obj: JSONObject, index: Int): NotebookBlock {
        val id = obj.optString("id", "blk_${index + 1}").ifBlank { "blk_${index + 1}" }
        val type = BlockType.fromRaw(obj.optString("type", "paragraph"))
        val text = obj.optStringOrNull("text")
            ?: obj.optStringOrNull("content")
            ?: obj.optStringOrNull("body")
            ?: obj.optStringOrNull("explanation")
            ?: ""
        val term = obj.optStringOrNull("term")
            ?: obj.optStringOrNull("title")
            ?: obj.optStringOrNull("label")
        val imagePath = obj.optStringOrNull("imagePath")
            ?: obj.optStringOrNull("imageFile")
            ?: obj.optStringOrNull("image")
            ?: obj.optStringOrNull("src")
        val caption = obj.optStringOrNull("caption")
        val rawAspect = obj.optDouble("aspectRatio", 1.45).toFloat()
        val aspectRatio = if (rawAspect.isFinite() && rawAspect > 0f) {
            rawAspect.coerceIn(0.55f, 3.0f)
        } else {
            1.45f
        }
        val colorHex = obj.optStringOrNull("color") ?: obj.optStringOrNull("colorHex")

        val itemsArray = obj.optJSONArray("items") ?: obj.optJSONArray("bullets")
        val items = parseNotebookListItems(itemsArray, id)

        val startFrac = obj.optDouble("startFrac", 0.0).toFloat().coerceIn(0f, 0.999f)
        val rawEndFrac = obj.optDouble("endFrac", 1.0).toFloat().coerceIn(0.001f, 1f)
        val endFrac = maxOf(startFrac + 0.001f, rawEndFrac).coerceAtMost(1f)
        val startMs = obj.optLongOrNull("startMs")?.takeIf { it >= 0L }
        val endMs = obj.optLongOrNull("endMs")?.takeIf { it >= 0L }
        val speechAnchor = parseSpeechAnchor(obj)

        // v1.4.1 optional inline emphasis & rich teacher writing fields
        val emphasis = parseStringList(obj, "emphasis")
        val heading = obj.optStringOrNull("heading")
            ?: if (type == BlockType.TABLE) obj.optStringOrNull("title") else null
        val headers = parseStringList(obj, "headers")
        val rows = parseStringMatrix(obj.optJSONArray("rows"))

        val leftTitle = obj.optStringOrNull("leftTitle")
        val leftItems = parseStringList(obj, "leftItems")
        val rightTitle = obj.optStringOrNull("rightTitle")
        val rightItems = parseStringList(obj, "rightItems")
        val centerLabel = obj.optStringOrNull("centerLabel")
        val leftColor = obj.optStringOrNull("leftColor")
        val rightColor = obj.optStringOrNull("rightColor")

        val root = obj.optStringOrNull("root")
        val branches = parseMindMapBranches(obj.optJSONArray("branches"))

        val braceTitle = obj.optStringOrNull("braceTitle")
            ?: if (type == BlockType.BRACE) obj.optStringOrNull("title") else null
        val braceItems = parseStringList(obj, "braceItems")
            ?: if (type == BlockType.BRACE && items.isNotEmpty()) items.map { it.text } else null
        val braceColor = obj.optStringOrNull("braceColor") ?: if (type == BlockType.BRACE) colorHex else null

        val icon = obj.optStringOrNull("icon")
            ?: if (type == BlockType.DOODLE) obj.optStringOrNull("name") else null

        val focusEvents = parseDiagramFocusEvents(obj.optJSONArray("focusEvents"))

        return NotebookBlock(
            id = id,
            type = type,
            text = text,
            term = term,
            items = items,
            imagePath = imagePath,
            caption = caption,
            aspectRatio = aspectRatio,
            colorHex = colorHex,
            startFrac = startFrac,
            endFrac = endFrac,
            startMs = startMs,
            endMs = endMs,
            speechAnchor = speechAnchor,
            emphasis = emphasis,
            heading = heading,
            headers = headers,
            rows = rows,
            leftTitle = leftTitle,
            leftItems = leftItems,
            rightTitle = rightTitle,
            rightItems = rightItems,
            centerLabel = centerLabel,
            leftColor = leftColor,
            rightColor = rightColor,
            root = root,
            branches = branches,
            braceTitle = braceTitle,
            braceItems = braceItems,
            braceColor = braceColor,
            icon = icon,
            focusEvents = focusEvents,
        )
    }

    private fun parseDiagramFocusEvents(array: JSONArray?): List<DiagramFocusEvent>? {
        if (array == null || array.length() == 0) return null
        val result = ArrayList<DiagramFocusEvent>(array.length())
        for (i in 0 until array.length()) {
            val evObj = array.optJSONObject(i) ?: continue
            val anchor = evObj.optStringOrNull("anchor").orEmpty()
            val x = evObj.optDoubleOrNull("x")?.toFloat()?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
            val y = evObj.optDoubleOrNull("y")?.toFloat()?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
            // Skip completely unresolvable cues lacking both anchor name and inline coordinates
            if (anchor.isBlank() && (x == null || y == null)) continue
            val w = evObj.optDoubleOrNull("w")?.toFloat()?.takeIf { it.isFinite() && it > 0.005f }?.coerceIn(0.01f, 1f)
            val h = evObj.optDoubleOrNull("h")?.toFloat()?.takeIf { it.isFinite() && it > 0.005f }?.coerceIn(0.01f, 1f)
            val zoom = evObj.optDoubleOrNull("zoom")?.toFloat()?.takeIf { it.isFinite() }?.coerceIn(1.0f, 2.6f)
            result.add(
                DiagramFocusEvent(
                    anchor = anchor,
                    label = evObj.optStringOrNull("label") ?: evObj.optStringOrNull("text"),
                    colorHex = evObj.optStringOrNull("color") ?: evObj.optStringOrNull("colorHex"),
                    zoom = zoom,
                    x = x,
                    y = y,
                    w = if (w != null && h != null) w else null,
                    h = if (w != null && h != null) h else null,
                    startMs = evObj.optLongOrNull("startMs")?.takeIf { it >= 0L },
                    endMs = evObj.optLongOrNull("endMs")?.takeIf { it >= 0L },
                    startFrac = evObj.optDoubleOrNull("startFrac")?.toFloat()?.coerceIn(0f, 0.999f),
                    endFrac = evObj.optDoubleOrNull("endFrac")?.toFloat()?.coerceIn(0.001f, 1f),
                    speechAnchor = parseSpeechAnchor(evObj),
                )
            )
        }
        return result.takeIf { it.isNotEmpty() }
    }

    private fun parseStringList(obj: JSONObject, key: String): List<String>? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val arr = obj.optJSONArray(key)
        if (arr == null) {
            val single = obj.optStringOrNull(key)
            return single?.let { listOf(it) }
        }
        if (arr.length() == 0) return null
        val result = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val value = arr.optString(i, "").trim()
            if (value.isNotEmpty()) {
                result.add(value)
            }
        }
        return result.takeIf { it.isNotEmpty() }
    }

    private fun parseStringMatrix(array: JSONArray?): List<List<String>>? {
        if (array == null || array.length() == 0) return null
        val rows = ArrayList<List<String>>(array.length())
        for (i in 0 until array.length()) {
            val rowArr = array.optJSONArray(i) ?: continue
            val cells = ArrayList<String>(rowArr.length())
            for (j in 0 until rowArr.length()) {
                cells.add(if (rowArr.isNull(j)) "" else rowArr.optString(j, "").trim())
            }
            if (cells.any { it.isNotEmpty() }) {
                rows.add(cells)
            }
        }
        return rows.takeIf { it.isNotEmpty() }
    }

    private fun parseMindMapBranches(array: JSONArray?): List<MindMapBranch>? {
        if (array == null || array.length() == 0) return null
        val result = ArrayList<MindMapBranch>(array.length())
        for (i in 0 until array.length()) {
            val bObj = array.optJSONObject(i) ?: continue
            val label = bObj.optStringOrNull("label")
                ?: bObj.optStringOrNull("title")
                ?: continue
            val color = bObj.optStringOrNull("color") ?: bObj.optStringOrNull("colorHex")
            val children = parseStringList(bObj, "children").orEmpty()
            result.add(
                MindMapBranch(
                    label = label,
                    colorHex = color,
                    children = children,
                )
            )
        }
        return result.takeIf { it.isNotEmpty() }
    }

    private fun parseNotebookListItems(array: JSONArray?, blockId: String): List<NotebookListItem> {
        if (array == null || array.length() == 0) return emptyList()
        val result = ArrayList<NotebookListItem>(array.length())
        for (i in 0 until array.length()) {
            val raw = array.opt(i) ?: continue
            when (raw) {
                is String -> {
                    val trimmed = raw.trim()
                    if (trimmed.isNotEmpty()) {
                        result.add(NotebookListItem(id = "${blockId}_it_$i", text = trimmed))
                    }
                }
                is JSONObject -> {
                    val itemText = raw.optStringOrNull("text")
                        ?: raw.optStringOrNull("content")
                        ?: continue
                    val itemId = raw.optString("id", "${blockId}_it_$i").ifBlank { "${blockId}_it_$i" }
                    result.add(
                        NotebookListItem(
                            id = itemId,
                            text = itemText,
                            startMs = raw.optLongOrNull("startMs")?.takeIf { it >= 0L },
                            endMs = raw.optLongOrNull("endMs")?.takeIf { it >= 0L },
                            startFrac = raw.optDoubleOrNull("startFrac")?.toFloat()?.coerceIn(0f, 0.999f),
                            endFrac = raw.optDoubleOrNull("endFrac")?.toFloat()?.coerceIn(0.001f, 1f),
                            speechAnchor = parseSpeechAnchor(raw),
                            emphasis = parseStringList(raw, "emphasis"),
                        )
                    )
                }
            }
        }
        return result
    }

    private fun parseWords(array: JSONArray?): List<TimedWord> {
        if (array == null || array.length() == 0) return emptyList()
        val result = ArrayList<TimedWord>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val wordText = obj.optStringOrNull("w")
                ?: obj.optStringOrNull("word")
                ?: obj.optStringOrNull("text")
                ?: continue
            val startMs = obj.optLong("startMs", 0L).coerceAtLeast(0L)
            val endMs = obj.optLong("endMs", startMs + 250L).coerceAtLeast(startMs)
            result.add(TimedWord(w = wordText, startMs = startMs, endMs = endMs))
        }
        return result.sortedBy { it.startMs }
    }

    private fun parseElement(obj: JSONObject, index: Int): BoardElement {
        val id = obj.optString("id", "el_${index + 1}").ifBlank { "el_${index + 1}" }
        val type = ElementType.fromRaw(obj.optString("type", "box"))

        val cx = obj.optDoubleOrNull("cx")
        val cy = obj.optDoubleOrNull("cy")
        val r = obj.optDoubleOrNull("r") ?: obj.optDoubleOrNull("radius")

        val x = if (cx != null && r != null && !obj.has("x")) {
            (cx - r).toFloat()
        } else {
            obj.optDouble("x", 0.0).toFloat()
        }
        val y = if (cy != null && r != null && !obj.has("y")) {
            (cy - r).toFloat()
        } else {
            obj.optDouble("y", 0.0).toFloat()
        }
        val w = if (r != null && !obj.has("w")) {
            (r * 2.0).toFloat()
        } else {
            obj.optDouble("w", 0.0).toFloat()
        }
        val h = if (r != null && !obj.has("h")) {
            (r * 2.0).toFloat()
        } else {
            obj.optDouble("h", 0.0).toFloat()
        }

        val x1 = obj.optDouble("x1", x.toDouble()).toFloat()
        val y1 = obj.optDouble("y1", y.toDouble()).toFloat()
        val x2 = obj.optDouble("x2", (x + w).toDouble()).toFloat()
        val y2 = obj.optDouble("y2", (y + h).toDouble()).toFloat()

        val text = obj.optStringOrNull("text") ?: obj.optStringOrNull("label")
        val colorHex = obj.optString("color", "#2F5D8C").ifBlank { "#2F5D8C" }
        val fillColorHex = obj.optStringOrNull("fillColor") ?: obj.optStringOrNull("fill")
        val strokeWidth = obj.optDouble("strokeWidth", 3.2).toFloat().coerceIn(1f, 14f)
        val fontSizeSp = obj.optDoubleOrNull("fontSize")?.toFloat()?.coerceIn(8f, 48f)
        val bold = obj.optBoolean("bold", false)
        val dashed = obj.optBoolean("dashed", false)
        val imagePath = obj.optStringOrNull("imagePath")
            ?: obj.optStringOrNull("imageFile")
            ?: obj.optStringOrNull("image")
            ?: obj.optStringOrNull("src")
            ?: obj.optStringOrNull("path")

        val points = parsePoints(obj.optJSONArray("points"))
        val startFrac = obj.optDouble("startFrac", 0.0).toFloat().coerceIn(0f, 0.999f)
        val rawEndFrac = obj.optDouble("endFrac", 1.0).toFloat().coerceIn(0.001f, 1f)
        val endFrac = maxOf(startFrac + 0.001f, rawEndFrac).coerceAtMost(1f)
        val startMs = obj.optLongOrNull("startMs")?.takeIf { it >= 0L }
        val endMs = obj.optLongOrNull("endMs")?.takeIf { it >= 0L }
        val triggerWord = obj.optStringOrNull("triggerWord")
        val speechAnchor = parseSpeechAnchor(obj)

        return BoardElement(
            id = id,
            type = type,
            x = x,
            y = y,
            w = w,
            h = h,
            x1 = x1,
            y1 = y1,
            x2 = x2,
            y2 = y2,
            text = text,
            colorHex = colorHex,
            fillColorHex = fillColorHex,
            strokeWidth = strokeWidth,
            fontSizeSp = fontSizeSp,
            bold = bold,
            dashed = dashed,
            imagePath = imagePath,
            points = points,
            startFrac = startFrac,
            endFrac = endFrac,
            startMs = startMs,
            endMs = endMs,
            triggerWord = triggerWord,
            speechAnchor = speechAnchor,
        )
    }

    private fun parseSpeechAnchor(obj: JSONObject): SpeechAnchor? {
        if (!obj.has("speechAnchor") || obj.isNull("speechAnchor")) return null
        val anchorObj = obj.optJSONObject("speechAnchor")
        if (anchorObj != null) {
            val startWord = anchorObj.optStringOrNull("startWord")
                ?: anchorObj.optStringOrNull("start")
                ?: anchorObj.optStringOrNull("word")
            val endWord = anchorObj.optStringOrNull("endWord")
                ?: anchorObj.optStringOrNull("end")
            return if (startWord != null || endWord != null) {
                SpeechAnchor(startWord = startWord, endWord = endWord)
            } else {
                null
            }
        }
        val rawStr = obj.optStringOrNull("speechAnchor")
        return rawStr?.let { SpeechAnchor(startWord = it, endWord = null) }
    }

    private fun parsePoints(array: JSONArray?): List<NormalizedPoint> {
        if (array == null || array.length() == 0) return emptyList()
        val list = ArrayList<NormalizedPoint>(array.length())
        for (i in 0 until array.length()) {
            val item = array.opt(i)
            when (item) {
                is JSONObject -> list.add(
                    NormalizedPoint(
                        x = item.optDouble("x", 0.0).toFloat(),
                        y = item.optDouble("y", 0.0).toFloat(),
                    )
                )
                is JSONArray -> if (item.length() >= 2) {
                    list.add(
                        NormalizedPoint(
                            x = item.optDouble(0, 0.0).toFloat(),
                            y = item.optDouble(1, 0.0).toFloat(),
                        )
                    )
                }
            }
        }
        return list
    }

    fun parseColor(hex: String?, fallback: Color = Color(0xFF2F5D8C)): Color {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color(android.graphics.Color.parseColor(hex.trim()))
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }

    fun snapshotToJson(
        snapshot: BridgeStateSnapshot,
        extra: Map<String, Any?> = emptyMap(),
        diagramAnchors: Map<String, List<String>>? = null,
    ): JSONObject {
        val visibleArr = JSONArray()
        snapshot.visibleElementIds.forEach { visibleArr.put(it) }
        return JSONObject().apply {
            extra.forEach { (k, v) -> put(k, v) }
            put("lessonId", snapshot.lessonId)
            put("title", snapshot.title)
            put("currentStepIndex", snapshot.currentStepIndex)
            put("totalSteps", snapshot.totalSteps)
            put("isPlaying", snapshot.isPlaying)
            put("visibleElementIds", visibleArr)
            put("stepId", snapshot.stepId)
            put("stepLabel", snapshot.stepLabel)
            put("progress", (snapshot.progress * 1000f).toInt() / 1000.0)
            put("positionMs", snapshot.positionMs)
            if (diagramAnchors != null) {
                val anchorsObj = JSONObject()
                diagramAnchors.forEach { (diagramName, names) ->
                    anchorsObj.put(diagramName, JSONArray(names))
                }
                put("diagramAnchors", anchorsObj)
            }
        }
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key, "").takeIf { it.isNotBlank() }
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val value = optDouble(key, Double.NaN)
        return value.takeUnless { it.isNaN() }
    }

    private fun JSONObject.optLongOrNull(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return runCatching { getLong(key) }.getOrNull()
            ?: runCatching { getDouble(key).toLong() }.getOrNull()
    }
}
