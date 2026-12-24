package com.romit.liveboardtutor.server

import com.romit.liveboardtutor.data.BridgePreferences
import com.romit.liveboardtutor.data.DiagramAnchor
import com.romit.liveboardtutor.data.DiagramAnchorStore
import com.romit.liveboardtutor.data.LessonParser
import com.romit.liveboardtutor.data.LessonRepository
import com.romit.liveboardtutor.player.TutorController
import fi.iki.elonen.NanoHTTPD
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

class LocalBridgeServer(
    port: Int,
    private val controller: TutorController,
    private val repository: LessonRepository,
    private val preferences: BridgePreferences,
    private val anchorStore: DiagramAnchorStore,
    private val onEndpointHit: (String) -> Unit,
) : NanoHTTPD(LOCAL_HOST, port) {

    override fun serve(session: IHTTPSession): Response {
        val method = session.method
        val uri = session.uri.trimEnd('/').ifEmpty { "/" }

        return try {
            val response = when {
                method == Method.GET && uri == "/ping" -> {
                    onEndpointHit("GET /ping")
                    jsonResponse(
                        Response.Status.OK,
                        JSONObject()
                            .put("status", "ok")
                            .put("app", "LiveBoard Tutor")
                            .put("port", listeningPort)
                    )
                }

                method == Method.GET && uri == "/state" -> {
                    onEndpointHit("GET /state")
                    val snapshot = controller.snapshotState()
                    jsonResponse(
                        Response.Status.OK,
                        LessonParser.snapshotToJson(
                            snapshot,
                            diagramAnchors = anchorStore.listAllAnchorNames(),
                        )
                    )
                }

                method == Method.POST && uri == "/pause" -> {
                    onEndpointHit("POST /pause")
                    val snapshot = controller.pause(eventMessage = "Paused via bridge")
                    jsonResponse(Response.Status.OK, LessonParser.snapshotToJson(snapshot))
                }

                method == Method.POST && uri == "/resume" -> {
                    onEndpointHit("POST /resume")
                    val snapshot = controller.resume(eventMessage = "Resumed via bridge")
                    jsonResponse(Response.Status.OK, LessonParser.snapshotToJson(snapshot))
                }

                method == Method.POST && uri == "/draw" -> {
                    onEndpointHit("POST /draw")
                    handleDraw(session)
                }

                method == Method.POST && uri == "/insert-step" -> {
                    onEndpointHit("POST /insert-step")
                    handleInsertStep(session)
                }

                method == Method.POST && uri == "/upload" -> {
                    onEndpointHit("POST /upload")
                    handleUpload(session)
                }

                method == Method.POST && uri == "/anchors" -> {
                    onEndpointHit("POST /anchors")
                    handleSaveAnchors(session)
                }

                else -> {
                    jsonResponse(
                        Response.Status.NOT_FOUND,
                        JSONObject()
                            .put("error", "Unknown endpoint")
                            .put("method", method.name)
                            .put("path", uri)
                            .put("endpoints", org.json.JSONArray(listOf("GET /ping", "GET /state", "POST /pause", "POST /resume", "POST /draw", "POST /insert-step", "POST /upload", "POST /anchors")))
                    )
                }
            }
            response.addHeader("Cache-Control", "no-store")
            response
        } catch (ex: IllegalArgumentException) {
            jsonResponse(
                Response.Status.BAD_REQUEST,
                JSONObject().put("error", ex.message ?: "Bad request")
            )
        } catch (ex: org.json.JSONException) {
            jsonResponse(
                Response.Status.BAD_REQUEST,
                JSONObject().put("error", "Invalid JSON payload: ${ex.message}")
            )
        } catch (ex: Exception) {
            jsonResponse(
                Response.Status.INTERNAL_ERROR,
                JSONObject().put("error", ex.message ?: "Internal server error")
            )
        }
    }

    private fun handleDraw(session: IHTTPSession): Response {
        val rawBytes = readBodyBytes(session, MAX_JSON_BYTES)
        val body = rawBytes.toString(Charsets.UTF_8).trim()
        if (body.isEmpty()) {
            throw IllegalArgumentException("Request body is empty")
        }
        val parsed = LessonParser.parseDrawPayload(body)
        var decodedAudioCount = 0
        for (asset in parsed.pendingAudioAssets) {
            repository.saveBase64Audio(parsed.lesson.lessonId, asset)
            decodedAudioCount++
        }
        val savedFile = repository.saveLesson(parsed.lesson)
        val startStep = (parsed.startStepIndex ?: 0).let { idx ->
            if (parsed.lesson.steps.isEmpty()) 0 else idx.coerceIn(0, parsed.lesson.steps.lastIndex)
        }
        val autoPlay = parsed.autoPlay ?: preferences.autoPlayOnDraw
        val snapshot = controller.loadLesson(
            lesson = parsed.lesson,
            startStepIndex = startStep,
            autoPlay = autoPlay,
            eventMessage = "Loaded \"${parsed.lesson.title}\" via bridge",
        )
        return jsonResponse(
            Response.Status.OK,
            LessonParser.snapshotToJson(
                snapshot,
                extra = mapOf(
                    "status" to "ok",
                    "savedPath" to savedFile.absolutePath,
                    "audioFilesDecoded" to decodedAudioCount,
                )
            )
        )
    }

    private fun handleInsertStep(session: IHTTPSession): Response {
        val rawBytes = readBodyBytes(session, MAX_JSON_BYTES)
        val body = rawBytes.toString(Charsets.UTF_8).trim()
        if (body.isEmpty()) {
            throw IllegalArgumentException("Request body is empty")
        }
        val parsed = LessonParser.parseInsertStepPayload(body)
        if (!repository.lessonExists(parsed.lessonId)) {
            throw IllegalArgumentException("Lesson '${parsed.lessonId}' not found")
        }
        val audioSaved = parsed.pendingAudioAsset?.let { asset ->
            repository.saveBase64Audio(parsed.lessonId, asset).name
        }
        val (updatedLesson, insertedIndex) = repository.insertStep(
            lessonId = parsed.lessonId,
            afterStepIndex = parsed.afterStepIndex,
            stepJson = parsed.stepJson,
        )
        val notice = if (parsed.step.isDoubt) {
            "Inserted doubt step \"${parsed.step.label}\""
        } else {
            "Inserted step \"${parsed.step.label}\""
        }
        val snapshot = controller.applyInsertedStep(
            updatedLesson = updatedLesson,
            insertedStepIndex = insertedIndex,
            jumpToStep = parsed.jumpToStep,
            autoPlay = parsed.autoPlay,
            eventMessage = notice,
        )
        return jsonResponse(
            Response.Status.OK,
            LessonParser.snapshotToJson(
                snapshot,
                extra = mapOf(
                    "status" to "ok",
                    "insertedStepIndex" to insertedIndex,
                    "audioFileSaved" to (audioSaved ?: ""),
                )
            )
        )
    }

    private fun handleUpload(session: IHTTPSession): Response {
        val params = session.parameters
        val target = params["target"]?.firstOrNull()?.lowercase()
        val toDiagrams = target == "diagrams"
        val lessonId = params["lessonId"]?.firstOrNull()?.takeIf { it.isNotBlank() }
        if (!toDiagrams && lessonId == null) {
            throw IllegalArgumentException("Missing query param: lessonId (or use target=diagrams)")
        }
        val filename = params["filename"]?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Missing query param: filename")
        val saved = streamUploadToAsset(
            session = session,
            lessonId = lessonId,
            rawFileName = filename,
            maxBytes = MAX_ASSET_BYTES,
            toDiagramsDir = toDiagrams,
        )
        val savedBytes = saved.length()
        if (savedBytes <= 0L) {
            saved.delete()
            throw IllegalArgumentException("Upload body is empty")
        }
        return jsonResponse(
            Response.Status.OK,
            JSONObject()
                .put("status", "ok")
                .put("target", if (toDiagrams) "diagrams" else "lesson")
                .put("lessonId", lessonId?.let { LessonParser.sanitizeLessonId(it) } ?: "")
                .put("filename", saved.name)
                .put("bytes", savedBytes)
                .put("savedPath", saved.absolutePath)
        )
    }

    private fun handleSaveAnchors(session: IHTTPSession): Response {
        val rawBytes = readBodyBytes(session, MAX_JSON_BYTES)
        val body = rawBytes.toString(Charsets.UTF_8).trim()
        if (body.isEmpty()) {
            throw IllegalArgumentException("Request body is empty")
        }
        val root = JSONObject(body)

        val diagramsArr = root.optJSONArray("diagrams")
        if (diagramsArr != null) {
            if (diagramsArr.length() == 0) {
                throw IllegalArgumentException("Field 'diagrams' must not be empty")
            }
            val batch = ArrayList<Pair<String, List<DiagramAnchor>>>(diagramsArr.length())
            for (i in 0 until diagramsArr.length()) {
                val entryObj = diagramsArr.optJSONObject(i)
                    ?: throw IllegalArgumentException("diagrams[$i] must be an object")
                batch.add(parseDiagramAnchorsEntry(entryObj, prefix = "diagrams[$i]."))
            }
            var totalSaved = 0
            val savedMap = JSONObject()
            for ((diagramName, anchors) in batch) {
                anchorStore.saveAnchors(diagramName, anchors)
                val persistedCount = anchorStore.loadAnchors(diagramName).size
                savedMap.put(diagramName, persistedCount)
                totalSaved += persistedCount
            }
            return jsonResponse(
                Response.Status.OK,
                JSONObject()
                    .put("status", "ok")
                    .put("diagramCount", batch.size)
                    .put("savedCount", totalSaved)
                    .put("saved", savedMap)
            )
        }

        val (diagramName, anchors) = parseDiagramAnchorsEntry(root, prefix = "")
        val savedFile = anchorStore.saveAnchors(diagramName, anchors)
        val persistedCount = anchorStore.loadAnchors(diagramName).size
        return jsonResponse(
            Response.Status.OK,
            JSONObject()
                .put("status", "ok")
                .put("diagram", diagramName)
                .put("savedCount", persistedCount)
                .put("savedPath", savedFile.absolutePath)
        )
    }

    private fun parseDiagramAnchorsEntry(
        obj: JSONObject,
        prefix: String,
    ): Pair<String, List<DiagramAnchor>> {
        val rawDiagram = obj.optString("diagram", "").trim()
        if (rawDiagram.isEmpty() ||
            rawDiagram.contains('/') ||
            rawDiagram.contains('\\') ||
            rawDiagram.contains("..") ||
            DiagramAnchorStore.sanitizeDiagramKey(rawDiagram) == null
        ) {
            throw IllegalArgumentException("Invalid or unsafe ${prefix}diagram filename: '$rawDiagram'")
        }
        val anchorsArr = obj.optJSONArray("anchors")
            ?: throw IllegalArgumentException("Missing required array: ${prefix}anchors")

        val anchors = ArrayList<DiagramAnchor>(anchorsArr.length())
        for (i in 0 until anchorsArr.length()) {
            val aObj = anchorsArr.optJSONObject(i)
                ?: throw IllegalArgumentException("${prefix}anchors[$i] must be an object")
            val normName = DiagramAnchorStore.normalizeAnchorName(aObj.optString("name", ""))
            if (normName.isEmpty()) {
                throw IllegalArgumentException("${prefix}anchors[$i].name is required")
            }
            val rawX = aObj.optDouble("x", Double.NaN).toFloat()
            val rawY = aObj.optDouble("y", Double.NaN).toFloat()
            if (!rawX.isFinite() || !rawY.isFinite()) {
                throw IllegalArgumentException("${prefix}anchors[$i] requires finite numeric x and y")
            }
            val hasW = aObj.has("w") && !aObj.isNull("w")
            val hasH = aObj.has("h") && !aObj.isNull("h")
            val w = if (hasW) {
                val rawW = aObj.optDouble("w", Double.NaN).toFloat()
                if (!rawW.isFinite() || rawW <= 0f) {
                    throw IllegalArgumentException("${prefix}anchors[$i].w must be finite and > 0")
                }
                rawW.coerceIn(0.01f, 1f)
            } else null
            val h = if (hasH) {
                val rawH = aObj.optDouble("h", Double.NaN).toFloat()
                if (!rawH.isFinite() || rawH <= 0f) {
                    throw IllegalArgumentException("${prefix}anchors[$i].h must be finite and > 0")
                }
                rawH.coerceIn(0.01f, 1f)
            } else null
            val label = if (aObj.has("label") && !aObj.isNull("label")) {
                aObj.optString("label", "").trim().takeIf { it.isNotEmpty() }
            } else null

            anchors.add(
                DiagramAnchor(
                    name = normName,
                    x = rawX.coerceIn(0f, 1f),
                    y = rawY.coerceIn(0f, 1f),
                    w = if (w != null && h != null) w else null,
                    h = if (w != null && h != null) h else null,
                    label = label,
                )
            )
        }
        return rawDiagram to anchors
    }

    /**
     * Streams POST /upload directly to disk without pre-allocating a full 25 MB ByteArray in heap.
     */
    private fun streamUploadToAsset(
        session: IHTTPSession,
        lessonId: String?,
        rawFileName: String,
        maxBytes: Int,
        toDiagramsDir: Boolean,
    ): java.io.File {
        val headers = session.headers
        val contentLength = headers.entries
            .firstOrNull { it.key.equals("content-length", ignoreCase = true) }
            ?.value
            ?.toLongOrNull()

        if (contentLength != null) {
            if (contentLength < 0L) throw IllegalArgumentException("Invalid Content-Length")
            if (contentLength > maxBytes) {
                throw IllegalArgumentException("Payload exceeds ${maxBytes / (1024 * 1024)} MB limit")
            }
            if (contentLength == 0L) {
                throw IllegalArgumentException("Upload body is empty")
            }
            val bounded = BoundedInputStream(session.inputStream, contentLength)
            return repository.saveAsset(
                lessonId = lessonId,
                rawFileName = rawFileName,
                input = bounded,
                maxBytes = maxBytes.toLong(),
                toDiagramsDir = toDiagramsDir,
            )
        }

        val transferEncoding = headers.entries
            .firstOrNull { it.key.equals("transfer-encoding", ignoreCase = true) }
            ?.value
        if (transferEncoding?.contains("chunked", ignoreCase = true) == true) {
            return repository.saveAsset(
                lessonId = lessonId,
                rawFileName = rawFileName,
                input = session.inputStream,
                maxBytes = maxBytes.toLong(),
                toDiagramsDir = toDiagramsDir,
            )
        }

        val rawBytes = readBodyBytes(session, maxBytes)
        if (rawBytes.isEmpty()) {
            throw IllegalArgumentException("Upload body is empty")
        }
        return repository.saveAsset(
            lessonId = lessonId,
            rawFileName = rawFileName,
            input = ByteArrayInputStream(rawBytes),
            maxBytes = maxBytes.toLong(),
            toDiagramsDir = toDiagramsDir,
        )
    }

    private class BoundedInputStream(
        private val delegate: InputStream,
        private var remaining: Long,
    ) : InputStream() {
        override fun read(): Int {
            if (remaining <= 0L) return -1
            val b = delegate.read()
            if (b >= 0) remaining--
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (remaining <= 0L) return -1
            val toRead = minOf(len.toLong(), remaining).toInt()
            val n = delegate.read(b, off, toRead)
            if (n > 0) remaining -= n.toLong()
            return n
        }
    }

    /**
     * Reads raw HTTP body bytes reliably regardless of Content-Type charset quirks in NanoHTTPD.
     */
    private fun readBodyBytes(session: IHTTPSession, maxBytes: Int): ByteArray {
        val headers = session.headers
        val contentLengthHeader = headers.entries
            .firstOrNull { it.key.equals("content-length", ignoreCase = true) }
            ?.value
        val contentLength = contentLengthHeader?.toLongOrNull()

        if (contentLength != null) {
            if (contentLength < 0L) throw IllegalArgumentException("Invalid Content-Length")
            if (contentLength > maxBytes) {
                throw IllegalArgumentException("Payload exceeds ${maxBytes / (1024 * 1024)} MB limit")
            }
            val size = contentLength.toInt()
            val result = ByteArray(size)
            var offset = 0
            val stream = session.inputStream
            while (offset < size) {
                val read = stream.read(result, offset, size - offset)
                if (read <= 0) break
                offset += read
            }
            return if (offset == size) result else result.copyOf(offset)
        }

        val transferEncoding = headers.entries
            .firstOrNull { it.key.equals("transfer-encoding", ignoreCase = true) }
            ?.value
        if (transferEncoding?.contains("chunked", ignoreCase = true) == true) {
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            val stream = session.inputStream
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                if (out.size() + read > maxBytes) {
                    throw IllegalArgumentException("Payload exceeds ${maxBytes / (1024 * 1024)} MB limit")
                }
                out.write(buf, 0, read)
            }
            return out.toByteArray()
        }

        // Fallback to NanoHTTPD's built-in parser when neither Content-Length nor chunked is set
        val files = HashMap<String, String>()
        session.parseBody(files)
        val postData = files["postData"] ?: return ByteArray(0)
        val bytes = postData.toByteArray(Charsets.UTF_8)
        if (bytes.size > maxBytes) {
            throw IllegalArgumentException("Payload exceeds ${maxBytes / (1024 * 1024)} MB limit")
        }
        return bytes
    }

    private fun jsonResponse(status: Response.Status, obj: JSONObject): Response =
        newFixedLengthResponse(status, MIME_JSON, obj.toString())

    companion object {
        const val LOCAL_HOST = "127.0.0.1"
        private const val MIME_JSON = "application/json; charset=utf-8"
        private const val MAX_JSON_BYTES = 24 * 1024 * 1024
        private const val MAX_ASSET_BYTES = 25 * 1024 * 1024
    }
}
