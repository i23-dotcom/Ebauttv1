package com.ebauts.tv

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Loads and parses an M3U/M3U8 playlist from a source string that is either
 * an http(s) URL, a content:// URI (e.g. picked via the system file picker
 * in Settings), or a plain local file path. Network/disk access happens
 * here, so callers must invoke this off the main thread (e.g. from a
 * coroutine or background thread).
 */
object PlaylistLoader {

    fun load(context: Context, source: String): List<Channel> {
        val stream = when {
            source.startsWith("http://") || source.startsWith("https://") -> {
                val connection = URL(source).openConnection() as HttpURLConnection
                connection.connectTimeout = 15_000
                connection.readTimeout = 15_000
                connection.inputStream
            }
            source.startsWith("content://") -> {
                context.contentResolver.openInputStream(Uri.parse(source))
                    ?: error("Couldn't open the selected playlist file.")
            }
            else -> {
                FileInputStream(File(source))
            }
        }

        return stream.use { M3uParser.parse(it) }
    }
}
