package com.romit.liveboardtutor.data

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

data class ParsedDrawPayload(
    val lesson: Lesson,
    val startStepIndex: Int?,
    val autoPlay: Boolean?,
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

    fun parseDrawPayload(rawJson: String): ParsedDrawPayload {
        val root = JSONObject(rawJson)
        val lesson = parseLesson(root)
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
        )
    }

    fun parseLesson(rawJson: String): Lesson = parseLesson(JSONObject(rawJson))

    fun parseLesson(root: JSONObject): Lesson {
        val rawId = root.optString("lessonId", "").ifBlank {
            root.optString("id", "untitled_lesson")
        }
        val lessonId = sanitizeLessonId(rawId)
        val title = root.optString("title", "").ifBlank { lessonId.replace('_', ' ') }
        val stepsArray = root.optJSONArray("steps") ?: JSONArray()
        val steps = ArrayList<LessonStep>(stepsArray.length())

        for (i in 0 until stepsArray.length()) {
            val stepObj = stepsArray.optJSONObject(i) ?: continue
            val stepId = stepObj.optString("id", "step_${i + 1}").ifBlank { "step_${i + 1}" }
            val label = stepObj.optString("label", "Step ${i + 1}").ifBlank { "Step ${i + 1}" }
            val narration = stepObj.optString("narration", "")
            val audioFile = stepObj.optStringOrNull("audioFile")
                ?: stepObj.optStringOrNull("audio")
                ?: stepObj.optStringOrNull("audioPath")
            val durationMs = when {
                stepObj.has("durationMs") && !stepObj.isNull("durationMs") -> stepObj.optLong("durationMs", 0L).takeIf { it > 0L }
                stepObj.has("durationSec") && !stepObj.isNull("durationSec") -> (stepObj.optDouble("durationSec", 0.0) * 1000.0).toLong().takeIf { it > 0L }
                else -> null
            }
            val clearPrevious = stepObj.optBoolean("clearPrevious", false)
            val elementsArray = stepObj.optJSONArray("elements") ?: JSONArray()
            val elements = ArrayList<BoardElement>(elementsArray.length())
            for (j in 0 until elementsArray.length()) {
                val elObj = elementsArray.optJSONObject(j) ?: continue
                elements.add(parseElement(elObj, j))
            }
            steps.add(
                LessonStep(
                    id = stepId,
                    label = label,
                    narration = narration,
                    audioFile = audioFile,
                    durationMs = durationMs,
                    clearPrevious = clearPrevious,
                    elements = elements,
                )
            )
        }

        // Preserve canonical lesson JSON with sanitized lessonId & exact schema fields
        val persistedObj = JSONObject(root.toString())
        persistedObj.put("lessonId", lessonId)
        persistedObj.put("title", title)
        persistedObj.remove("startStepIndex")
        persistedObj.remove("autoPlay")

        return Lesson(
            lessonId = lessonId,
            title = title,
            steps = steps,
            rawJson = persistedObj.toString(2),
        )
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
        val colorHex = obj.optString("color", "#4F46E5").ifBlank { "#4F46E5" }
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
        )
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

    fun parseColor(hex: String?, fallback: Color = Color(0xFF4F46E5)): Color {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color(android.graphics.Color.parseColor(hex.trim()))
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }

    fun snapshotToJson(snapshot: BridgeStateSnapshot, extra: Map<String, Any?> = emptyMap()): JSONObject {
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
}
