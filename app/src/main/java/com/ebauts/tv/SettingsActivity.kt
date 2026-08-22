package com.ebauts.tv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

/**
 * Lets the user configure where their M3U/M3U8 playlist comes from: either
 * a URL (their own server, a licensed provider, etc.) or a local file path.
 * The value is just persisted here — LiveTvActivity does the actual loading.
 *
 * Also lets the user optionally require an active VPN before streaming, and
 * jump to Android's own VPN settings to connect one of their choice. This
 * only reads the device's current network state and links to system
 * settings — it doesn't implement or embed a VPN itself.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var vpnStatusText: TextView
    private lateinit var input: EditText
    private lateinit var statusText: TextView

    private val filePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        // Keep permission to read this file across app restarts.
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        input.setText(uri.toString())
        statusText.text = "Picked a file. Tap Save to use it."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        input = findViewById(R.id.playlistSourceInput)
        val saveButton = findViewById<Button>(R.id.saveButton)
        val resetButton = findViewById<Button>(R.id.resetButton)
        val browseButton = findViewById<Button>(R.id.browseButton)
        statusText = findViewById(R.id.statusText)

        browseButton.setOnClickListener {
            filePicker.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/x-mpegurl", "*/*"))
        }

        // Pre-fill with whatever is currently saved, if anything
        PlaylistRepository.getPlaylistSource(this)?.let { input.setText(it) }

        saveButton.setOnClickListener {
            val source = input.text.toString().trim()
            if (source.isEmpty()) {
                statusText.text = "Enter a playlist URL or file path first."
                return@setOnClickListener
            }
            PlaylistRepository.savePlaylistSource(this, source)
            statusText.text = "Saved. Go back to reload the channel list."
        }

        resetButton.setOnClickListener {
            PlaylistRepository.clearPlaylistSource(this)
            input.setText("")
            statusText.text = "Cleared. The app will use the bundled sample playlist."
        }

        // --- VPN section ---

        vpnStatusText = findViewById(R.id.vpnStatusText)
        val requireVpnSwitch = findViewById<Switch>(R.id.requireVpnSwitch)
        val openVpnSettingsButton = findViewById<Button>(R.id.openVpnSettingsButton)

        requireVpnSwitch.isChecked = PlaylistRepository.isVpnRequired(this)
        requireVpnSwitch.setOnCheckedChangeListener { _, checked ->
            PlaylistRepository.setRequireVpn(this, checked)
        }

        openVpnSettingsButton.setOnClickListener {
            VpnStatusHelper.openSystemVpnSettings(this)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshVpnStatus()
    }

    private fun refreshVpnStatus() {
        vpnStatusText.text = if (VpnStatusHelper.isVpnActive(this)) {
            "VPN status: connected"
        } else {
            "VPN status: not connected"
        }
    }
}
