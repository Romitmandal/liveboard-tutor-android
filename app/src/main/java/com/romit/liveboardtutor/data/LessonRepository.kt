package com.romit.liveboardtutor.data

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

class LessonRepository(context: Context) {
    private val lessonsRoot: File = File(context.filesDir, "lessons").apply { mkdirs() }

    fun ensureDemoLessonExists(): Lesson {
        val demoDir = lessonDir(DemoLessons.PHOTOSYNTHESIS_ID)
        val demoFile = File(demoDir, LESSON_FILE_NAME)
        if (!demoFile.exists()) {
            val demo = LessonParser.parseLesson(DemoLessons.PHOTOSYNTHESIS_JSON)
            saveLesson(demo)
            return demo
        }
        return loadLesson(DemoLessons.PHOTOSYNTHESIS_ID)
            ?: LessonParser.parseLesson(DemoLessons.PHOTOSYNTHESIS_JSON).also { saveLesson(it) }
    }

    fun resetDemoLesson(): Lesson {
        val demo = LessonParser.parseLesson(DemoLessons.PHOTOSYNTHESIS_JSON)
        saveLesson(demo)
        return demo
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
        if (target.exists()) {
            target.delete()
        }
        if (!tmp.renameTo(target)) {
            target.writeText(lesson.rawJson, Charsets.UTF_8)
            tmp.delete()
        }
        return target
    }

    /**
     * Safely writes an uploaded audio/image asset into filesDir/lessons/<lessonId>/<safeName>.
     */
    fun saveAsset(lessonId: String, rawFileName: String, input: InputStream, maxBytes: Long): File {
        val safeName = LessonParser.sanitizeFileName(rawFileName)
            ?: throw IllegalArgumentException("Invalid asset filename")
        val dir = lessonDir(lessonId)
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
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            return target
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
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
     * Resolves either a lesson-relative path (safely jailed inside filesDir/lessons/<lessonId>/)
     * or an explicit absolute/file:// path if readable.
     */
    fun resolveMediaFile(lessonId: String, rawRef: String?): File? {
        if (rawRef.isNullOrBlank()) return null
        val cleaned = rawRef.trim().removePrefix("file://")
        if (cleaned.startsWith('/')) {
            val absFile = File(cleaned)
            return absFile.takeIf { it.isFile && it.canRead() }
        }
        val baseDir = lessonDir(lessonId).canonicalFile
        val candidate = File(baseDir, cleaned).canonicalFile
        val basePrefix = baseDir.path + File.separator
        if (!candidate.path.startsWith(basePrefix)) {
            return null
        }
        return candidate.takeIf { it.isFile && it.canRead() }
    }

    companion object {
        const val LESSON_FILE_NAME = "lesson.json"
        private val AUDIO_EXTENSIONS = listOf(".mp3", ".wav", ".m4a", ".ogg", ".aac")
    }
}
