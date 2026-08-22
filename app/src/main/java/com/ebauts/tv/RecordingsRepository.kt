package com.ebauts.tv

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** A single recorded file already saved to the phone's storage. */
data class Recording(
    val displayName: String,
    val uri: Uri,
    val sizeBytes: Long,
    val dateAddedMs: Long
)

/**
 * Reads back whatever [StreamRecorder] has saved to Movies/EbautsTv - via
 * MediaStore on Android 10+, or by listing the folder directly on older
 * versions.
 */
object RecordingsRepository {

    fun list(context: Context): List<Recording> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            listFromMediaStore(context)
        } else {
            listFromLegacyFolder()
        }
    }

    private fun listFromMediaStore(context: Context): List<Recording> {
        val results = mutableListOf<Recording>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED
        )
        val selection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
        val args = arrayOf("Movies/EbautsTv%")

        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            args,
            "${MediaStore.Video.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                results.add(
                    Recording(
                        displayName = cursor.getString(nameCol) ?: "recording",
                        uri = uri,
                        sizeBytes = cursor.getLong(sizeCol),
                        dateAddedMs = cursor.getLong(dateCol) * 1000L
                    )
                )
            }
        }
        return results
    }

    private fun listFromLegacyFolder(): List<Recording> {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "EbautsTv")
        val files = dir.listFiles()?.filter { it.isFile } ?: emptyList()
        return files
            .sortedByDescending { it.lastModified() }
            .map { file ->
                Recording(
                    displayName = file.name,
                    uri = Uri.fromFile(file),
                    sizeBytes = file.length(),
                    dateAddedMs = file.lastModified()
                )
            }
    }
}
