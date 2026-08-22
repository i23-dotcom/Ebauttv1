package com.ebauts.tv

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Locale

class RecordingAdapter(
    private val recordings: List<Recording>,
    private val onRecordingClick: (Recording) -> Unit
) : RecyclerView.Adapter<RecordingAdapter.RecordingViewHolder>() {

    private val dateFormat = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())

    class RecordingViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val row: View = view.findViewById(R.id.recordingRow)
        val name: TextView = view.findViewById(R.id.recordingName)
        val details: TextView = view.findViewById(R.id.recordingDetails)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecordingViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_recording, parent, false)
        return RecordingViewHolder(view)
    }

    override fun onBindViewHolder(holder: RecordingViewHolder, position: Int) {
        val recording = recordings[position]
        holder.name.text = recording.displayName
        holder.details.text = "${formatSize(recording.sizeBytes)} \u2022 ${dateFormat.format(recording.dateAddedMs)}"
        holder.row.setOnClickListener { onRecordingClick(recording) }
    }

    override fun getItemCount(): Int = recordings.size

    private fun formatSize(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024) String.format("%.1f GB", mb / 1024.0) else String.format("%.1f MB", mb)
    }
}
