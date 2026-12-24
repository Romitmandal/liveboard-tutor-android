package com.romit.liveboardtutor.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

class LessonRepository(private val context: Context) {
    private val lessonsRoot: File = File(context.filesDir, "lessons").apply { mkdirs() }
    val diagramsRoot: File = File(context.filesDir, "diagrams").apply { mkdirs() }

    private val _mediaRevision = MutableStateFlow(0)
    val mediaRevision: StateFlow<Int> = _mediaRevision.asStateFlow()

    fun lessonExists(lessonId: String): Boolean {
        val safeId = LessonParser.sanitizeLessonId(lessonId)
        val file = File(File(lessonsRoot, safeId), LESSON_FILE_NAME)
        return file.isFile && file.canRead()
    }

    fun ensureDemoLessonExists(): Lesson {
        val demoDir = lessonDir(DemoLessons.PHOTOSYNTHESIS_ID)
        val demoFile = File(demoDir, LESSON_FILE_NAME)
        if (!demoFile.exists()) {
            val demo = LessonParser.parseLesson(DemoLessons.PHOTOSYNTHESIS_JSON)
            saveLesson(demo)
            return demo
        }
        val existingJson = runCatching { JSONObject(demoFile.readText(Charsets.UTF_8)) }.getOrNull()
        val storedVersion = existingJson?.optInt("demoVersion", 1) ?: 0
        val existing = loadLesson(DemoLessons.PHOTOSYNTHESIS_ID)
        val hasInsertedDoubt = existing?.steps?.any { it.isDoubt } == true
        if (existing == null || (storedVersion < DemoLessons.PHOTOSYNTHESIS_VERSION && !hasInsertedDoubt)) {
            val refreshed = LessonParser.parseLesson(DemoLessons.PHOTOSYNTHESIS_JSON)
            saveLesson(refreshed)
            return refreshed
        }
        return existing
    }

    fun ensureNotebookDemoExists(): Lesson {
        val demoDir = lessonDir(DemoLessons.DIGESTION_NOTEBOOK_ID)
        val demoFile = File(demoDir, LESSON_FILE_NAME)
        if (!demoFile.exists()) {
            val demo = LessonParser.parseLesson(DemoLessons.DIGESTION_NOTEBOOK_JSON)
            saveLesson(demo)
            return demo
        }
        val existingJson = runCatching { JSONObject(demoFile.readText(Charsets.UTF_8)) }.getOrNull()
        val storedVersion = existingJson?.optInt("demoVersion", 0) ?: 0
        val existing = loadLesson(DemoLessons.DIGESTION_NOTEBOOK_ID)
        val hasInsertedDoubt = existing?.steps?.any { it.isDoubt } == true
        if (existing == null || (storedVersion < DemoLessons.DIGESTION_NOTEBOOK_VERSION && !hasInsertedDoubt)) {
            val refreshed = LessonParser.parseLesson(DemoLessons.DIGESTION_NOTEBOOK_JSON)
            saveLesson(refreshed)
            return refreshed
        }
        return existing
    }

    fun resetDemoLesson(): Lesson {
        saveLesson(LessonParser.parseLesson(DemoLessons.PHOTOSYNTHESIS_JSON))
        val notebookDemo = LessonParser.parseLesson(DemoLessons.DIGESTION_NOTEBOOK_JSON)
        saveLesson(notebookDemo)
        return notebookDemo
    }

    fun lessonDir(lessonId: String): File {
        val safeId = LessonParser.sanitizeLessonId(lessonId)
        val dir = File(lessonsRoot, safeId)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    /**
     * Atomically writes lesson.json while strictly preserving all sibling audio/image files
     * inside filesDir/lessons/<lessonId>/.
     */
    fun saveLesson(lesson: Lesson): File {
        val dir = lessonDir(lesson.lessonId)
        val target = File(dir, LESSON_FILE_NAME)
        val tmp = File(dir, "$LESSON_FILE_NAME.tmp")
        tmp.writeText(lesson.rawJson, Charsets.UTF_8)
        // POSIX rename replaces existing target atomically without deleting first
        if (!tmp.renameTo(target)) {
            target.writeText(lesson.rawJson, Charsets.UTF_8)
            tmp.delete()
        }
        return target
    }

    /**
     * Safely writes an uploaded audio/image asset into filesDir/lessons/<lessonId>/<safeName>
     * or filesDir/diagrams/<safeName> when target="diagrams".
     */
    fun saveAsset(
        lessonId: String?,
        rawFileName: String,
        input: InputStream,
        maxBytes: Long,
        toDiagramsDir: Boolean = false,
    ): File {
        val safeName = LessonParser.sanitizeFileName(rawFileName)
            ?: throw IllegalArgumentException("Invalid asset filename")
        val dir = if (toDiagramsDir || lessonId.isNullOrBlank()) {
            diagramsRoot.apply { mkdirs() }
        } else {
            lessonDir(lessonId)
        }
        val target = File(dir, safeName)
        val tmp = File(dir, "$safeName.tmp")
        var total = 0L
        try {
            FileOutputStream(tmp).use { out ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        throw IllegalArgumentException("Asset exceeds maximum size (${maxBytes / (1024 * 1024)} MB)")
                    }
                    out.write(buf, 0, read)
                }
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            if (IMAGE_EXTENSIONS.any { safeName.endsWith(it, ignoreCase = true) }) {
                _mediaRevision.value = _mediaRevision.value + 1
            }
            return target
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
    }

    /**
     * Safely decodes an optional base64 audio string (stripping any data: URI prefix)
     * and writes it atomically into filesDir/lessons/<lessonId>/<fileName>.
     */
    fun saveBase64Audio(
        lessonId: String,
        asset: PendingAudioAsset,
        maxBytes: Long = 25L * 1024L * 1024L,
    ): File {
        val raw = asset.base64Data.trim()
        val commaIdx = raw.indexOf(',')
        val cleaned = if (raw.startsWith("data:", ignoreCase = true) && commaIdx >= 0) {
            raw.substring(commaIdx + 1)
        } else {
            raw
        }
        val decoded = try {
            Base64.decode(cleaned, Base64.DEFAULT)
        } catch (ex: IllegalArgumentException) {
            throw IllegalArgumentException("Invalid audioBase64 for step '${asset.stepId}': ${ex.message}")
        }
        if (decoded.isEmpty()) {
            throw IllegalArgumentException("Decoded audioBase64 for step '${asset.stepId}' is empty")
        }
        if (decoded.size.toLong() > maxBytes) {
            throw IllegalArgumentException("Decoded audio exceeds ${maxBytes / (1024 * 1024)} MB limit")
        }
        return saveAsset(
            lessonId = lessonId,
            rawFileName = asset.fileName,
            input = ByteArrayInputStream(decoded),
            maxBytes = maxBytes,
            toDiagramsDir = false,
        )
    }

    /**
     * Inserts a new step immediately after [afterStepIndex] inside an existing lesson.json
     * without deleting existing steps or sibling audio/image files.
     * Returns Pair(updatedLesson, insertedIndex).
     */
    fun insertStep(
        lessonId: String,
        afterStepIndex: Int?,
        stepJson: JSONObject,
    ): Pair<Lesson, Int> {
        val safeId = LessonParser.sanitizeLessonId(lessonId)
        val file = File(lessonDir(safeId), LESSON_FILE_NAME)
        if (!file.isFile || !file.canRead()) {
            throw IllegalArgumentException("Lesson '$safeId' not found")
        }
        val root = JSONObject(file.readText(Charsets.UTF_8))
        val existingSteps = root.optJSONArray("steps") ?: JSONArray()
        val insertAt = if (afterStepIndex == null) {
            existingSteps.length()
        } else {
            (afterStepIndex + 1).coerceIn(0, existingSteps.length())
        }

        val updatedSteps = JSONArray()
        for (i in 0 until existingSteps.length()) {
            if (i == insertAt) {
                updatedSteps.put(stepJson)
            }
            updatedSteps.put(existingSteps.get(i))
        }
        if (insertAt >= existingSteps.length()) {
            updatedSteps.put(stepJson)
        }
        root.put("steps", updatedSteps)

        val updatedLesson = LessonParser.parseLesson(root)
        saveLesson(updatedLesson)
        return updatedLesson to insertAt
    }

    fun loadLesson(lessonId: String): Lesson? {
        val file = File(lessonDir(lessonId), LESSON_FILE_NAME)
        if (!file.isFile || !file.canRead()) return null
        return runCatching { LessonParser.parseLesson(file.readText(Charsets.UTF_8)) }.getOrNull()
    }

    fun listLessons(): List<StoredLessonSummary> {
        val dirs = lessonsRoot.listFiles { f -> f.isDirectory } ?: return emptyList()
        val summaries = ArrayList<StoredLessonSummary>(dirs.size)
        for (dir in dirs) {
            val lessonFile = File(dir, LESSON_FILE_NAME)
            if (!lessonFile.isFile) continue
            val lesson = runCatching { LessonParser.parseLesson(lessonFile.readText(Charsets.UTF_8)) }.getOrNull()
                ?: continue
            val audioCount = dir.listFiles { f ->
                f.isFile && AUDIO_EXTENSIONS.any { ext -> f.name.endsWith(ext, ignoreCase = true) }
            }?.size ?: 0
            summaries.add(
                StoredLessonSummary(
                    lessonId = lesson.lessonId,
                    title = lesson.title,
                    stepCount = lesson.steps.size,
                    audioFileCount = audioCount,
                    updatedAtMs = lessonFile.lastModified(),
                    isNotebookMode = lesson.isNotebookMode,
                    dirName = dir.name,
                )
            )
        }
        return summaries.sortedByDescending { it.updatedAtMs }
    }

    fun deleteLesson(lessonId: String): Boolean {
        val safeId = LessonParser.sanitizeLessonId(lessonId)
        val dir = File(lessonsRoot, safeId)
        return dir.exists() && dir.deleteRecursively()
    }

    /**
     * Resolves a media file inside filesDir/lessons/<lessonId>/, absolute/file:// path,
     * or the default filesDir/diagrams/ directory.
     */
    fun resolveMediaFile(lessonId: String?, rawRef: String?): File? {
        if (rawRef.isNullOrBlank()) return null
        val cleaned = rawRef.trim().removePrefix("file://")
        if (cleaned.startsWith('/')) {
            // Confine absolute/file:// paths to app-owned filesDir/cacheDir
            val candidate = runCatching { File(cleaned).canonicalFile }.getOrNull() ?: return null
            val filesPrefix = context.filesDir.canonicalFile.path + File.separator
            val cachePrefix = context.cacheDir.canonicalFile.path + File.separator
            if (candidate.path.startsWith(filesPrefix) || candidate.path.startsWith(cachePrefix)) {
                return candidate.takeIf { it.isFile && it.canRead() }
            }
            return null
        }
        if (!lessonId.isNullOrBlank()) {
            val safeId = LessonParser.sanitizeLessonId(lessonId)
            val existingLessonDir = File(lessonsRoot, safeId)
            if (existingLessonDir.isDirectory) {
                resolveInsideDir(existingLessonDir, cleaned)?.let { return it }
            }
        }
        resolveInsideDir(diagramsRoot, cleaned)?.let { return it }
        return null
    }

    /**
     * Resolves and decodes a downsampled ImageBitmap from:
     * 1) filesDir/lessons/<lessonId>/<imagePath> (when lessonId is non-null)
     * 2) app-confined absolute/file:// path
     * 3) content:// URI
     * 4) default filesDir/diagrams/<imagePath>
     * 5) user-selected SAF ScienceDiagrams tree URI
     */
    fun loadImageBitmap(
        lessonId: String?,
        rawRef: String?,
        diagramsTreeUri: String?,
        maxDim: Int = 1024,
    ): ImageBitmap? {
        if (rawRef.isNullOrBlank()) return null
        val ref = rawRef.trim()

        // 1, 2, 4: Local filesystem (lesson dir -> absolute -> filesDir/diagrams/)
        resolveMediaFile(lessonId, ref)?.let { file ->
            decodeBitmapFromFile(file.absolutePath, maxDim)?.let { return it }
        }

        // 3: Explicit content:// URI
        if (ref.startsWith("content://")) {
            return decodeBitmapFromUri(Uri.parse(ref), maxDim)
        }

        // 5: User-selected SAF ScienceDiagrams folder
        if (!diagramsTreeUri.isNullOrBlank()) {
            val childUri = findChildDocumentUri(Uri.parse(diagramsTreeUri), ref)
            if (childUri != null) {
                return decodeBitmapFromUri(childUri, maxDim)
            }
        }
        return null
    }

    /**
     * Lists discovered diagram filenames from both the selected SAF `ScienceDiagrams` folder
     * and the default `filesDir/diagrams/` directory (deduplicated, sorted).
     */
    fun listAvailableDiagrams(diagramsTreeUri: String?): List<String> {
        val seenLower = LinkedHashSet<String>()
        val result = ArrayList<String>()

        diagramsRoot.listFiles { f ->
            f.isFile && IMAGE_EXTENSIONS.any { ext -> f.name.endsWith(ext, ignoreCase = true) }
        }?.forEach { file ->
            if (seenLower.add(file.name.lowercase())) {
                result.add(file.name)
            }
        }

        if (!diagramsTreeUri.isNullOrBlank()) {
            runCatching {
                val treeUri = Uri.parse(diagramsTreeUri)
                val docId = DocumentsContract.getTreeDocumentId(treeUri)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                context.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                    ),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(nameCol)?.takeIf { it.isNotBlank() } ?: continue
                        val mime = cursor.getString(mimeCol).orEmpty()
                        val isImg = mime.startsWith("image/") ||
                            IMAGE_EXTENSIONS.any { ext -> name.endsWith(ext, ignoreCase = true) }
                        if (isImg && seenLower.add(name.lowercase())) {
                            result.add(name)
                        }
                    }
                }
            }
        }

        return result.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    fun countDiagramsInFolder(diagramsTreeUri: String?): Int {
        return listAvailableDiagrams(diagramsTreeUri).size
    }

    private fun resolveInsideDir(dir: File, relative: String): File? {
        val baseDir = dir.canonicalFile
        val candidate = runCatching { File(baseDir, relative).canonicalFile }.getOrNull() ?: return null
        val basePrefix = baseDir.path + File.separator
        if (!candidate.path.startsWith(basePrefix)) return null
        return candidate.takeIf { it.isFile && it.canRead() }
    }

    private fun findChildDocumentUri(treeUri: Uri, targetRelativePath: String): Uri? {
        val segments = targetRelativePath.trim('/').split('/').filter { it.isNotBlank() && it != "." && it != ".." }
        if (segments.isEmpty()) return null
        return runCatching {
            var currentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            for ((index, seg) in segments.withIndex()) {
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDocId)
                var matchedId: String? = null
                var matchedMime: String? = null
                context.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                    ),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    while (cursor.moveToNext()) {
                        val displayName = cursor.getString(nameCol) ?: continue
                        if (displayName.equals(seg, ignoreCase = true)) {
                            matchedId = cursor.getString(idCol)
                            matchedMime = cursor.getString(mimeCol)
                            break
                        }
                    }
                }
                val foundId = matchedId ?: return@runCatching null
                if (index < segments.lastIndex && matchedMime != DocumentsContract.Document.MIME_TYPE_DIR) {
                    return@runCatching null
                }
                currentDocId = foundId
            }
            DocumentsContract.buildDocumentUriUsingTree(treeUri, currentDocId)
        }.getOrNull()
    }

    private fun decodeBitmapFromFile(path: String, maxDim: Int): ImageBitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
    }.getOrNull()

    private fun decodeBitmapFromUri(uri: Uri, maxDim: Int): ImageBitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
        }
    }.getOrNull()

    private fun computeSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        while (width / sample > maxDim || height / sample > maxDim) {
            sample *= 2
        }
        return sample
    }

    companion object {
        const val LESSON_FILE_NAME = "lesson.json"
        private val AUDIO_EXTENSIONS = listOf(".mp3", ".wav", ".m4a", ".ogg", ".aac")
        private val IMAGE_EXTENSIONS = listOf(".png", ".jpg", ".jpeg", ".webp")
    }
}
