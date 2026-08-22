package com.ebauts.tv

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

/**
 * Plays a single stream URL (HLS/.m3u8 or any format Media3 supports) passed
 * in via EXTRA_STREAM_URL. Media3's ExoPlayer handles HLS parsing, adaptive
 * bitrate switching, and playback controls out of the box.
 *
 * Controls are custom overlays rather than PlayerView's built-in (tap-to-
 * reveal) controller, so record/pause/rewind are always visible:
 *  - Bottom-center: rewind 10s and play/pause.
 *  - Top-right: record, plus the REC timer while recording (see
 *    [StreamRecorder] for how recording works and its limits).
 *
 * Rewind uses ExoPlayer's built-in seekBack() within whatever live window
 * the stream's own playlist/buffer currently holds - for most live HLS
 * sources that's a rolling window of the last several segments (commonly
 * tens of seconds up to a few minutes, depending on the source), not
 * unlimited DVR back to when you tuned in.
 */
class PlayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_STREAM_URL = "extra_stream_url"
        const val EXTRA_STREAM_NAME = "extra_stream_name"
        private const val SEEK_INCREMENT_MS = 10_000L
    }

    private var player: ExoPlayer? = null
    private lateinit var recorder: StreamRecorder
    private lateinit var recordButton: ImageButton
    private lateinit var recordingTimerText: TextView
    private lateinit var rewindButton: ImageButton
    private lateinit var playPauseButton: ImageButton
    private var streamUrl: String = ""
    private var streamName: String = ""

    private val timerHandler = Handler(Looper.getMainLooper())
    private var recordingStartMs = 0L
    private val timerRunnable = object : Runnable {
        override fun run() {
            val elapsedSeconds = (System.currentTimeMillis() - recordingStartMs) / 1000
            val hours = elapsedSeconds / 3600
            val minutes = (elapsedSeconds % 3600) / 60
            val seconds = elapsedSeconds % 60
            recordingTimerText.text = if (hours > 0) {
                String.format("REC %d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format("REC %02d:%02d", minutes, seconds)
            }
            timerHandler.postDelayed(this, 1000)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updatePlayPauseIcon(isPlaying)
        }
    }

    private val requestStoragePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startRecording()
            } else {
                Toast.makeText(this, "Storage permission is needed to record.", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)

        streamUrl = intent.getStringExtra(EXTRA_STREAM_URL) ?: run { finish(); return }
        streamName = intent.getStringExtra(EXTRA_STREAM_NAME) ?: getString(R.string.app_name)
        title = streamName

        recorder = StreamRecorder(this)

        val playerView = findViewById<PlayerView>(R.id.playerView)
        recordButton = findViewById(R.id.recordButton)
        recordingTimerText = findViewById(R.id.recordingTimerText)
        rewindButton = findViewById(R.id.rewindButton)
        playPauseButton = findViewById(R.id.playPauseButton)

        val exoPlayer = ExoPlayer.Builder(this)
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .build()
        player = exoPlayer
        playerView.player = exoPlayer
        exoPlayer.addListener(playerListener)

        val mediaItem = MediaItem.fromUri(streamUrl)
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        recordButton.setOnClickListener {
            if (recorder.isRecording) stopRecording() else requestRecording()
        }

        rewindButton.setOnClickListener { rewind() }

        playPauseButton.setOnClickListener { togglePlayPause() }
    }

    private fun rewind() {
        val exoPlayer = player ?: return
        if (!exoPlayer.isCurrentMediaItemSeekable) {
            Toast.makeText(
                this,
                "Rewind isn't available yet on this channel - give it a few seconds to buffer.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        exoPlayer.seekBack()
    }

    private fun togglePlayPause() {
        val exoPlayer = player ?: return
        exoPlayer.playWhenReady = !exoPlayer.playWhenReady
    }

    private fun updatePlayPauseIcon(isPlaying: Boolean) {
        if (isPlaying) {
            playPauseButton.setImageResource(android.R.drawable.ic_media_pause)
            playPauseButton.contentDescription = "Pause"
        } else {
            playPauseButton.setImageResource(android.R.drawable.ic_media_play)
            playPauseButton.contentDescription = "Play"
        }
    }

    private fun requestRecording() {
        val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED

        if (needsPermission) {
            requestStoragePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            startRecording()
        }
    }

    private fun startRecording() {
        recorder.start(streamUrl, streamName) { message ->
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            stopRecording(silent = true)
        }
        recordingStartMs = System.currentTimeMillis()
        recordButton.setImageResource(android.R.drawable.presence_video_busy)
        recordButton.contentDescription = "Stop recording"
        recordingTimerText.visibility = View.VISIBLE
        timerHandler.post(timerRunnable)
    }

    private fun stopRecording(silent: Boolean = false) {
        if (!recorder.isRecording) return
        val result = recorder.stop()
        timerHandler.removeCallbacks(timerRunnable)
        recordingTimerText.visibility = View.GONE
        recordButton.setImageResource(android.R.drawable.presence_video_online)
        recordButton.contentDescription = "Record"
        if (!silent) {
            Toast.makeText(this, "Saved \"${result.displayName}\" to Movies/EbautsTv", Toast.LENGTH_LONG).show()
        }
    }

    override fun onStop() {
        super.onStop()
        player?.pause()
        if (recorder.isRecording) stopRecording()
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.removeListener(playerListener)
        player?.release()
        player = null
    }
}
