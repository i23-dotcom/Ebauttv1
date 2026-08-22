package com.ebauts.tv

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import java.io.File
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Records a live stream to the phone's own storage.
 *
 * How it works: while [PlayerActivity] shows the stream through ExoPlayer,
 * this class opens its own separate HTTP connection to the same URL on a
 * background thread and copies the raw bytes straight to a file as they
 * arrive - a plain "tap the pipe" recorder, not a re-encode.
 *
 * This works well for the continuous MPEG-TS / MP4 stream URLs that most
 * IPTV playlists point at. It does NOT stitch together a segmented HLS
 * (.m3u8) source into one playable file - for an .m3u8 URL this only saves
 * the manifest/segment bytes returned at that URL, not a joined recording.
 * Properly recording HLS would mean parsing the playlist, downloading and
 * concatenating each media segment as the live window advances (Media3's
 * `HlsDownloader` is the supported building block for that) - a bigger
 * feature; ask if you want it built out.
 *
 * Storage: on Android 10+ (API 29+) recordings are written through
 * MediaStore into the public Movies/EbautsTv collection, so they show up
 * in the device's own Gallery/Files apps with no storage permission
 * needed (apps can always write their own MediaStore entries). On older
 * versions they're written directly to the public Movies/EbautsTv folder,
 * which needs WRITE_EXTERNAL_STORAGE - requested by [PlayerActivity]
 * before a recording starts.
 */
class StreamRecorder(private val context: Context) {

    data class RecordingResult(val displayName: String, val uri: Uri?, val file: File?)

    @Volatile
    var isRecording = false
        private set

    private var recordingThread: Thread? = null
    @Volatile private var stopRequested = false
    private var pendingUri: Uri? = null
    private var pendingFile: File? = null
    private var displayName: String = ""
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Starts recording [streamUrl] in the background. [onError] is called on the main thread. */
    fun start(streamUrl: String, channelName: String, onError: (String) -> Unit) {
        if (isRecording) return

        val safeName = channelName
            .replace(Regex("[^A-Za-z0-9 _-]"), "")
            .trim()
            .ifBlank { "recording" }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        displayName = "${safeName}_$timestamp.ts"

        stopRequested = false
        recordingThread = Thread({
            var connection: HttpURLConnection? = null
            try {
                val out = openOutput()
                    ?: throw IllegalStateException("Couldn't create a file in Movies/EbautsTv.")

                isRecording = true

                connection = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    instanceFollowRedirects = true
                }
                connection.connect()

                connection.inputStream.use { input ->
                    out.use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (!stopRequested) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                        }
                    }
                }
            } catch (error: Exception) {
                if (!stopRequested) {
                    postError(onError, "Recording stopped: ${error.message ?: "connection error"}")
                }
            } finally {
                connection?.disconnect()
                isRecording = false
                finalizePendingMediaStoreEntry()
            }
        }, "StreamRecorderThread")
        recordingThread?.start()
    }

    /** Stops the recording (if any) and returns where it was saved. Safe to call when not recording. */
    fun stop(): RecordingResult {
        stopRequested = true
        recordingThread?.join(3_000)
        recordingThread = null
        return RecordingResult(displayName, pendingUri, pendingFile)
    }

    private fun openOutput(): OutputStream? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp2t")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/EbautsTv")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            pendingUri = uri
            resolver.openOutputStream(uri)
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "EbautsTv")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, displayName)
            pendingFile = file
            file.outputStream()
        }
    }

    private fun finalizePendingMediaStoreEntry() {
        val uri = pendingUri ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            context.contentResolver.update(uri, values, null, null)
        }
    }

    private fun postError(onError: (String) -> Unit, message: String) {
        mainHandler.post { onError(message) }
    }
}
