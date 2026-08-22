package com.ebauts.tv

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Landing screen with a decoder-style top tab row (Watch Now / Search /
 * Planner), a live preview box of the last-tuned channel top-right, and a
 * dual dropdown under the active tab: a menu on the left ("Go to Live TV",
 * "My Recordings", "Audio Channels") and the playlist's channel groups on
 * the right ("All Channels" plus one row per group-title found in the
 * loaded playlist). Tapping a group opens LiveTvActivity filtered to it.
 */
class HomeActivity : AppCompatActivity() {

    private var previewPlayer: ExoPlayer? = null
    private lateinit var groupsPanel: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        groupsPanel = findViewById(R.id.groupsPanel)

        findViewById<TextView>(R.id.menuGoToLiveTv).setOnClickListener {
            startActivity(Intent(this, LiveTvActivity::class.java))
        }

        findViewById<TextView>(R.id.menuAudioChannels).setOnClickListener {
            Toast.makeText(this, "Audio Channels coming soon", Toast.LENGTH_SHORT).show()
        }

        findViewById<TextView>(R.id.menuRecordings).setOnClickListener {
            startActivity(Intent(this, RecordingsActivity::class.java))
        }

        findViewById<TextView>(R.id.tabSearch).setOnClickListener {
            startActivity(Intent(this, BrowserActivity::class.java))
        }

        findViewById<TextView>(R.id.tabPlanner).setOnClickListener {
            Toast.makeText(this, "Planner coming soon", Toast.LENGTH_SHORT).show()
        }

        findViewById<TextView>(R.id.groupAllChannels).setOnClickListener {
            openLiveTv(groupFilter = null)
        }

        findViewById<TextView>(R.id.groupFavorites).setOnClickListener {
            openLiveTv(groupFilter = PlaylistRepository.FAVORITES_GROUP)
        }
    }

    override fun onResume() {
        super.onResume()
        loadChannelGroups()
        startPreview()
    }

    override fun onPause() {
        super.onPause()
        stopPreview()
    }

    private fun openLiveTv(groupFilter: String?) {
        val intent = Intent(this, LiveTvActivity::class.java)
        if (groupFilter != null) {
            intent.putExtra(LiveTvActivity.EXTRA_GROUP_FILTER, groupFilter)
        }
        startActivity(intent)
    }

    /** Loads the current playlist just to read its distinct group-titles for the right-hand panel. */
    private fun loadChannelGroups() {
        val source = PlaylistRepository.getPlaylistSource(this)

        CoroutineScope(Dispatchers.Main).launch {
            val channels = withContext(Dispatchers.IO) {
                runCatching {
                    if (source != null) {
                        PlaylistLoader.load(this@HomeActivity, source)
                    } else {
                        assets.open("sample_playlist.m3u8").use { M3uParser.parse(it) }
                    }
                }.getOrDefault(emptyList())
            }

            val groups = channels.mapNotNull { it.group }.distinct()
            populateGroupsPanel(groups)
        }
    }

    private fun populateGroupsPanel(groups: List<String>) {
        // Remove any group rows/dividers added by a previous load, keep "All Channels".
        while (groupsPanel.childCount > 1) {
            groupsPanel.removeViewAt(groupsPanel.childCount - 1)
        }

        for (group in groups) {
            val divider = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(1)
                )
                setBackgroundColor(0xFF4A5460.toInt())
            }
            groupsPanel.addView(divider)

            val row = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                text = group
                textSize = 16f
                setTextColor(0xFFFFFFFF.toInt())
                setBackgroundResource(R.drawable.dropdown_item_background)
                setPadding(dp(20), dp(16), dp(20), dp(16))
                isClickable = true
                isFocusable = true
                setOnClickListener { openLiveTv(groupFilter = group) }
            }
            groupsPanel.addView(row)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    /** Shows a small muted live preview of the last channel the user tuned, if any. */
    private fun startPreview() {
        val url = PlaylistRepository.getLastChannelUrl(this) ?: return
        val playerView = findViewById<PlayerView>(R.id.previewPlayerView)
        val placeholder = findViewById<TextView>(R.id.previewPlaceholderText)

        val exoPlayer = ExoPlayer.Builder(this).build()
        previewPlayer = exoPlayer
        exoPlayer.volume = 0f
        playerView.player = exoPlayer
        exoPlayer.setMediaItem(MediaItem.fromUri(url))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        placeholder.visibility = View.GONE
        playerView.visibility = View.VISIBLE
    }

    private fun stopPreview() {
        previewPlayer?.release()
        previewPlayer = null
    }
}
