package com.ebauts.tv

/**
 * Represents a single channel entry parsed from an M3U/M3U8 playlist.
 *
 * number - channel number (from tvg-chno if present, otherwise its position
 *          in the playlist)
 * name   - the display name of the channel (from #EXTINF)
 * logo   - optional logo URL (tvg-logo attribute)
 * group  - optional group/category (group-title attribute)
 * url    - the actual stream URL (.m3u8 or other) to hand to the player
 */
data class Channel(
    val number: Int,
    val name: String,
    val logo: String? = null,
    val group: String? = null,
    val url: String
)
