package com.ebauts.tv

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

/**
 * Minimal M3U / M3U8 playlist parser.
 *
 * Supports the common #EXTM3U + #EXTINF:-1 tvg-chno="..." tvg-logo="..."
 * group-title="...",Name followed by a stream URL on the next line format
 * used by most IPTV playlists.
 *
 * Point this at YOUR OWN playlist source (a URL you control, a bundled asset,
 * or a file the user supplies) — this class only parses structure, it doesn't
 * supply or discover any content itself.
 */
object M3uParser {

    fun parse(input: InputStream): List<Channel> {
        val reader = BufferedReader(InputStreamReader(input))
        val channels = mutableListOf<Channel>()

        var pendingName: String? = null
        var pendingLogo: String? = null
        var pendingGroup: String? = null
        var pendingNumber: Int? = null
        var autoNumber = 1

        reader.forEachLine { rawLine ->
            val line = rawLine.trim()
            when {
                line.startsWith("#EXTM3U") -> { /* header, nothing to do */ }

                line.startsWith("#EXTINF") -> {
                    // Everything after the last comma is the display name
                    val commaIndex = line.lastIndexOf(',')
                    pendingName = if (commaIndex != -1) line.substring(commaIndex + 1).trim() else "Unknown"

                    pendingLogo = Regex("""tvg-logo="([^"]*)"""").find(line)?.groupValues?.get(1)
                    pendingGroup = Regex("""group-title="([^"]*)"""").find(line)?.groupValues?.get(1)
                    pendingNumber = Regex("""tvg-chno="([^"]*)"""").find(line)
                        ?.groupValues?.get(1)?.toIntOrNull()
                }

                line.isNotEmpty() && !line.startsWith("#") -> {
                    // This line is the stream URL belonging to the previous #EXTINF
                    val name = pendingName ?: "Unknown"
                    val number = pendingNumber ?: autoNumber
                    channels.add(
                        Channel(
                            number = number,
                            name = name,
                            logo = pendingLogo,
                            group = pendingGroup,
                            url = line
                        )
                    )
                    autoNumber++
                    pendingName = null
                    pendingLogo = null
                    pendingGroup = null
                    pendingNumber = null
                }
            }
        }

        return channels
    }
}
