package com.ebauts.tv

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lists everything [StreamRecorder] has saved to the phone's storage; tapping one plays it back. */
class RecordingsActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var loadingIndicator: ProgressBar
    private lateinit var emptyStateText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_recordings)

        recyclerView = findViewById(R.id.recordingsList)
        recyclerView.layoutManager = LinearLayoutManager(this)
        loadingIndicator = findViewById(R.id.recordingsLoadingIndicator)
        emptyStateText = findViewById(R.id.recordingsEmptyText)
    }

    override fun onResume() {
        super.onResume()
        // Reload every time we come back, so a recording made moments ago shows up.
        loadRecordings()
    }

    private fun loadRecordings() {
        loadingIndicator.visibility = View.VISIBLE
        emptyStateText.visibility = View.GONE

        CoroutineScope(Dispatchers.Main).launch {
            val recordings = withContext(Dispatchers.IO) {
                RecordingsRepository.list(this@RecordingsActivity)
            }

            loadingIndicator.visibility = View.GONE

            if (recordings.isEmpty()) {
                recyclerView.visibility = View.GONE
                emptyStateText.visibility = View.VISIBLE
            } else {
                recyclerView.visibility = View.VISIBLE
                recyclerView.adapter = RecordingAdapter(recordings) { recording ->
                    val intent = Intent(this@RecordingsActivity, PlayerActivity::class.java)
                    intent.putExtra(PlayerActivity.EXTRA_STREAM_URL, recording.uri.toString())
                    intent.putExtra(PlayerActivity.EXTRA_STREAM_NAME, recording.displayName)
                    startActivity(intent)
                }
            }
        }
    }
}
