package com.ebauts.tv

import android.content.Context

/**
 * Persists the user-configured playlist source (a URL or local file path)
 * so it survives app restarts. Falls back to null when nothing has been
 * configured yet, so callers can decide to use the bundled sample playlist.
 */
object PlaylistRepository {

    private const val PREFS_NAME = "ebauts_tv_prefs"
    private const val KEY_PLAYLIST_SOURCE = "playlist_source"

    fun savePlaylistSource(context: Context, source: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PLAYLIST_SOURCE, source)
            .apply()
    }

    fun getPlaylistSource(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PLAYLIST_SOURCE, null)
    }

    fun clearPlaylistSource(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PLAYLIST_SOURCE)
            .apply()
    }

    // --- VPN requirement toggle ---

    private const val KEY_REQUIRE_VPN = "require_vpn"

    fun setRequireVpn(context: Context, required: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_REQUIRE_VPN, required)
            .apply()
    }

    fun isVpnRequired(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_REQUIRE_VPN, false)
    }

    // --- Last-tuned channel (drives the Home screen's live preview box) ---

    private const val KEY_LAST_CHANNEL_URL = "last_channel_url"
    private const val KEY_LAST_CHANNEL_NAME = "last_channel_name"

    fun saveLastChannel(context: Context, url: String, name: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_CHANNEL_URL, url)
            .putString(KEY_LAST_CHANNEL_NAME, name)
            .apply()
    }

    fun getLastChannelUrl(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_CHANNEL_URL, null)
    }

    fun getLastChannelName(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_CHANNEL_NAME, null)
    }

    // --- Favorites (keyed by channel stream URL) ---

    private const val KEY_FAVORITE_URLS = "favorite_channel_urls"

    /** Sentinel group name used for the synthetic "Favorites" filter on Home/Live TV. */
    const val FAVORITES_GROUP = "\u2605 Favorites"

    fun isFavorite(context: Context, channel: Channel): Boolean {
        return getFavoriteUrls(context).contains(channel.url)
    }

    fun toggleFavorite(context: Context, channel: Channel): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = HashSet(getFavoriteUrls(context))
        val nowFavorite = if (current.contains(channel.url)) {
            current.remove(channel.url)
            false
        } else {
            current.add(channel.url)
            true
        }
        prefs.edit().putStringSet(KEY_FAVORITE_URLS, current).apply()
        return nowFavorite
    }

    private fun getFavoriteUrls(context: Context): Set<String> {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_FAVORITE_URLS, emptySet()) ?: emptySet()
    }
}
