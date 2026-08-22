package com.ebauts.tv

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LiveTvActivity : AppCompatActivity() {

    companion object {
        private const val GRID_COLUMNS = 3

        /** Optional String extra: only show channels whose group-title matches this,
         *  or [PlaylistRepository.FAVORITES_GROUP] to show only favorited channels. */
        const val EXTRA_GROUP_FILTER = "extra_group_filter"
    }

    private var groupFilter: String? = null
    private var allChannels: List<Channel> = emptyList()
    private var searchQuery: String = ""

    private lateinit var recyclerView: RecyclerView
    private lateinit var loadingIndicator: ProgressBar
    private lateinit var emptyStateText: TextView
    private lateinit var selectedChannelText: TextView
    private lateinit var nowPlayingText: TextView
    private lateinit var searchInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_live_tv)

        recyclerView = findViewById(R.id.channelList)
        recyclerView.layoutManager = GridLayoutManager(this, GRID_COLUMNS)
        loadingIndicator = findViewById(R.id.loadingIndicator)
        emptyStateText = findViewById(R.id.emptyStateText)
        selectedChannelText = findViewById(R.id.selectedChannelText)
        nowPlayingText = findViewById(R.id.nowPlayingText)
        searchInput = findViewById(R.id.channelSearchInput)

        groupFilter = intent.getStringExtra(EXTRA_GROUP_FILTER)
        selectedChannelText.text = groupFilter ?: "All Channels"

        findViewById<ImageButton>(R.id.settingsButton).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString()?.trim() ?: ""
                applyFiltersAndShow()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    override fun onResume() {
        super.onResume()
        // Reload every time we come back to this screen, so a change made in
        // Settings (or a return from the player) is picked up immediately.
        loadPlaylist()
    }

    private fun loadPlaylist() {
        val source = PlaylistRepository.getPlaylistSource(this)

        setLoading(true)

        CoroutineScope(Dispatchers.Main).launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (source != null) {
                        PlaylistLoader.load(this@LiveTvActivity, source)
                    } else {
                        assets.open("sample_playlist.m3u8").use { M3uParser.parse(it) }
                    }
                }
            }

            setLoading(false)

            result.onSuccess { channels ->
                allChannels = channels
                applyFiltersAndShow()
            }.onFailure { error ->
                allChannels = emptyList()
                showEmptyState("Couldn't load playlist: ${error.message ?: "unknown error"}.\nCheck the source in Settings.")
            }
        }
    }

    private fun applyFiltersAndShow() {
        var channels = when (groupFilter) {
            null -> allChannels
            PlaylistRepository.FAVORITES_GROUP -> allChannels.filter { PlaylistRepository.isFavorite(this, it) }
            else -> allChannels.filter { it.group == groupFilter }
        }

        if (searchQuery.isNotEmpty()) {
            channels = channels.filter { it.name.contains(searchQuery, ignoreCase = true) }
        }

        if (channels.isEmpty()) {
            showEmptyState(
                when {
                    searchQuery.isNotEmpty() -> "No channels match \"$searchQuery\"."
                    groupFilter == PlaylistRepository.FAVORITES_GROUP -> "No favorites yet. Tap the star on a channel to add one."
                    groupFilter != null -> "No channels in \"$groupFilter\"."
                    else -> "This playlist has no channels."
                }
            )
        } else {
            showChannels(channels)
        }
    }

    private fun showChannels(channels: List<Channel>) {
        emptyStateText.visibility = View.GONE
        recyclerView.visibility = View.VISIBLE
        nowPlayingText.text = "Tap a channel above to preview it here"

        recyclerView.adapter = ChannelAdapter(
            channels = channels,
            isFavorite = { channel -> PlaylistRepository.isFavorite(this, channel) },
            onChannelClick = onChannelClick@{ channel ->
                if (PlaylistRepository.isVpnRequired(this) && !VpnStatusHelper.isVpnActive(this)) {
                    showVpnRequiredDialog()
                    return@onChannelClick
                }

                selectedChannelText.text = "${channel.number} ${channel.name}"
                nowPlayingText.text = "Now tuned: ${channel.number} ${channel.name}"
                PlaylistRepository.saveLastChannel(this, channel.url, channel.name)

                val intent = Intent(this, PlayerActivity::class.java)
                intent.putExtra(PlayerActivity.EXTRA_STREAM_URL, channel.url)
                intent.putExtra(PlayerActivity.EXTRA_STREAM_NAME, channel.name)
                startActivity(intent)
            },
            onFavoriteToggle = { channel ->
                PlaylistRepository.toggleFavorite(this, channel)
                // If we're currently viewing the Favorites filter, un-favoriting
                // should drop the channel out of the visible list immediately.
                if (groupFilter == PlaylistRepository.FAVORITES_GROUP) {
                    applyFiltersAndShow()
                }
            }
        )
    }

    private fun showVpnRequiredDialog() {
        AlertDialog.Builder(this)
            .setTitle("VPN required")
            .setMessage("You've turned on \"Require VPN before streaming\" in Settings. Connect a VPN to continue.")
            .setPositiveButton("Open VPN Settings") { _, _ ->
                VpnStatusHelper.openSystemVpnSettings(this)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showEmptyState(message: String) {
        recyclerView.visibility = View.GONE
        emptyStateText.visibility = View.VISIBLE
        emptyStateText.text = message
    }

    private fun setLoading(loading: Boolean) {
        loadingIndicator.visibility = if (loading) View.VISIBLE else View.GONE
    }
}
