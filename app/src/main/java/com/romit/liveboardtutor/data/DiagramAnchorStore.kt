package com.romit.liveboardtutor.data

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Normalized image-space anchor relative to the actual displayed image content rect
 * (NOT device screen or card margins).
 *
 * Coordinate convention (strictly consistent across storage, renderer, and editor):
 * - `(x, y)` is ALWAYS the **center** of the anchor in `[0.0f..1.0f]` image space.
 * - If both `w` and `h` are non-null and `> 0f`, this is a **focus region rectangle**
 *   centered at `(x, y)` with normalized width `w` and height `h`
 *   (i.e. top-left = `(x - w/2, y - h/2)`).
 * - Otherwise it is a **point anchor** at `(x, y)`.
 */
@Immutable
data class DiagramAnchor(
    val name: String,
    val x: Float,
    val y: Float,
    val w: Float? = null,
    val h: Float? = null,
    val label: String? = null,
) {
    val isRegion: Boolean
        get() = w != null && h != null && w > 0.005f && h > 0.005f
}

/**
 * Persists named anatomical anchors per diagram filename in:
 *   `filesDir/diagram_anchors/<safe_filename>.json`
 *
 * Exposes a reactive [revision] counter so active `InteractiveDiagramBlock`s update immediately
 * when anchors are saved or deleted from the on-phone Anchor Mode editor.
 */
class DiagramAnchorStore(context: Context) {
    private val anchorsRoot: File = File(context.applicationContext.filesDir, ANCHORS_DIR_NAME).apply {
        mkdirs()
    }
    private val lock = Any()
    private val cache = LinkedHashMap<String, List<DiagramAnchor>>()
    private var allAnchorNamesCache: Map<String, List<String>>? = null

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    /**
     * Loads authored anchors for [diagramFilename]. Returns an empty list gracefully
     * if no anchors exist yet or if the JSON file is unreadable/corrupt.
     */
    fun loadAnchors(diagramFilename: String?): List<DiagramAnchor> {
        val safeKey = sanitizeDiagramKey(diagramFilename) ?: return emptyList()
        synchronized(lock) {
            cache[safeKey]?.let { return it }
            val file = File(anchorsRoot, "$safeKey.json")
            val parsed = if (file.isFile && file.canRead()) {
                readAnchorsFile(file)
            } else {
                emptyList()
            }
            cache[safeKey] = parsed
            return parsed
        }
    }

    /**
     * Returns anchors indexed by normalized [DiagramAnchor.name] for O(1) lookup.
     */
    fun loadAnchorMap(diagramFilename: String?): Map<String, DiagramAnchor> {
        val list = loadAnchors(diagramFilename)
        if (list.isEmpty()) return emptyMap()
        val map = LinkedHashMap<String, DiagramAnchor>(list.size)
        for (a in list) {
            val key = normalizeAnchorName(a.name)
            if (key.isNotEmpty()) {
                map[key] = a
            }
        }
        return map
    }

    /**
     * Atomically writes anchors for [diagramFilename] to `filesDir/diagram_anchors/<safe>.json`,
     * updates the in-memory cache, and bumps [revision].
     */
    fun saveAnchors(diagramFilename: String, anchors: List<DiagramAnchor>): File {
        val safeKey = sanitizeDiagramKey(diagramFilename)
            ?: throw IllegalArgumentException("Invalid diagram filename: $diagramFilename")
        anchorsRoot.mkdirs()

        val cleaned = anchors.mapNotNull { raw ->
            val normName = normalizeAnchorName(raw.name)
            if (normName.isEmpty()) return@mapNotNull null
            val cx = raw.x.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: return@mapNotNull null
            val cy = raw.y.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: return@mapNotNull null
            val validW = raw.w?.takeIf { it.isFinite() && it > 0.005f }?.coerceIn(0.01f, 1f)
            val validH = raw.h?.takeIf { it.isFinite() && it > 0.005f }?.coerceIn(0.01f, 1f)
            val hasRegion = validW != null && validH != null
            DiagramAnchor(
                name = normName,
                x = cx,
                y = cy,
                w = if (hasRegion) validW else null,
                h = if (hasRegion) validH else null,
                label = raw.label?.trim()?.takeIf { it.isNotEmpty() },
            )
        }

        val jsonArr = JSONArray()
        for (a in cleaned) {
            val obj = JSONObject()
                .put("name", a.name)
                .put("x", round4(a.x))
                .put("y", round4(a.y))
            if (a.w != null && a.h != null) {
                obj.put("w", round4(a.w))
                obj.put("h", round4(a.h))
            }
            if (!a.label.isNullOrBlank()) {
                obj.put("label", a.label)
            }
            jsonArr.put(obj)
        }

        val rootObj = JSONObject()
            .put("diagram", diagramFilename.substringAfterLast('/').trim())
            .put("coordinateSystem", "normalized_center_0_1")
            .put("anchors", jsonArr)

        val target = File(anchorsRoot, "$safeKey.json")
        val tmp = File(anchorsRoot, "$safeKey.json.tmp")
        synchronized(lock) {
            if (cleaned.isEmpty()) {
                if (target.exists()) target.delete()
                cache[safeKey] = emptyList()
            } else {
                tmp.writeText(rootObj.toString(2), Charsets.UTF_8)
                // POSIX rename replaces existing target atomically without deleting first
                if (!tmp.renameTo(target)) {
                    target.writeText(rootObj.toString(2), Charsets.UTF_8)
                    tmp.delete()
                }
                cache[safeKey] = cleaned
            }
            allAnchorNamesCache = null
        }
        _revision.value = _revision.value + 1
        return target
    }

    /**
     * Deletes the anchor file for [diagramFilename] and notifies observers.
     */
    fun deleteAnchors(diagramFilename: String): Boolean {
        val safeKey = sanitizeDiagramKey(diagramFilename) ?: return false
        val removed = synchronized(lock) {
            cache.remove(safeKey)
            allAnchorNamesCache = null
            val file = File(anchorsRoot, "$safeKey.json")
            file.exists() && file.delete()
        }
        if (removed) {
            _revision.value = _revision.value + 1
        }
        return removed
    }

    /**
     * Returns all authored anchor names grouped by original diagram filename for `GET /state`,
     * e.g. `{ "fig5_6_human_alimentary_canal.jpeg": ["mouth", "stomach", "small_intestine"] }`.
     */
    fun listAllAnchorNames(): Map<String, List<String>> {
        synchronized(lock) {
            allAnchorNamesCache?.let { return it }
            val files = anchorsRoot.listFiles { f -> f.isFile && f.name.endsWith(".json", ignoreCase = true) }
                ?: run {
                    allAnchorNamesCache = emptyMap()
                    return emptyMap()
                }
            val result = sortedMapOf<String, List<String>>()
            for (file in files) {
                val (diagramName, anchors) = readAnchorsWithDiagramName(file)
                if (anchors.isNotEmpty()) {
                    result[diagramName] = anchors.map { it.name }
                }
            }
            val frozen = result.toMap()
            allAnchorNamesCache = frozen
            return frozen
        }
    }

    private fun readAnchorsFile(file: File): List<DiagramAnchor> =
        readAnchorsWithDiagramName(file).second

    private fun readAnchorsWithDiagramName(file: File): Pair<String, List<DiagramAnchor>> {
        val fallbackName = file.name.removeSuffix(".json")
        return runCatching<Pair<String, List<DiagramAnchor>>> {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val diagramName = root.optString("diagram", fallbackName).ifBlank { fallbackName }
            val arr = root.optJSONArray("anchors") ?: return@runCatching diagramName to emptyList<DiagramAnchor>()
            val list = ArrayList<DiagramAnchor>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = normalizeAnchorName(obj.optString("name", ""))
                if (name.isEmpty()) continue
                val x = obj.optDouble("x", Double.NaN).toFloat()
                val y = obj.optDouble("y", Double.NaN).toFloat()
                if (!x.isFinite() || !y.isFinite()) continue
                val w = if (obj.has("w") && !obj.isNull("w")) {
                    obj.optDouble("w", Double.NaN).toFloat().takeIf { it.isFinite() && it > 0.005f }
                } else null
                val h = if (obj.has("h") && !obj.isNull("h")) {
                    obj.optDouble("h", Double.NaN).toFloat().takeIf { it.isFinite() && it > 0.005f }
                } else null
                val label = if (obj.has("label") && !obj.isNull("label")) {
                    obj.optString("label", "").trim().takeIf { it.isNotEmpty() }
                } else null
                list.add(
                    DiagramAnchor(
                        name = name,
                        x = x.coerceIn(0f, 1f),
                        y = y.coerceIn(0f, 1f),
                        w = if (w != null && h != null) w.coerceIn(0.01f, 1f) else null,
                        h = if (w != null && h != null) h.coerceIn(0.01f, 1f) else null,
                        label = label,
                    )
                )
            }
            diagramName to list.toList()
        }.getOrDefault(fallbackName to emptyList<DiagramAnchor>())
    }

    private fun round4(value: Float): Double = (value.toDouble() * 10000.0).toLong() / 10000.0

    companion object {
        const val ANCHORS_DIR_NAME = "diagram_anchors"
        private val INVALID_ANCHOR_CHARS = Regex("[^a-z0-9_]+")
        private val MULTI_UNDERSCORE = Regex("_+")

        fun sanitizeDiagramKey(raw: String?): String? {
            val base = raw?.trim()?.substringAfterLast('/')?.substringAfterLast('\\')
                ?.takeIf { it.isNotBlank() } ?: return null
            return LessonParser.sanitizeFileName(base)?.lowercase()
        }

        fun normalizeAnchorName(raw: String?): String {
            return raw.orEmpty()
                .trim()
                .lowercase()
                .replace(INVALID_ANCHOR_CHARS, "_")
                .replace(MULTI_UNDERSCORE, "_")
                .trim('_')
                .take(48)
        }
    }
}
