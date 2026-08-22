package com.ebauts.tv

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ChannelAdapter(
    private val channels: List<Channel>,
    private val isFavorite: (Channel) -> Boolean,
    private val onChannelClick: (Channel) -> Unit,
    private val onFavoriteToggle: (Channel) -> Unit
) : RecyclerView.Adapter<ChannelAdapter.ChannelViewHolder>() {

    private var selectedPosition = RecyclerView.NO_POSITION

    class ChannelViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val row: View = view.findViewById(R.id.channelRow)
        val number: TextView = view.findViewById(R.id.channelNumber)
        val name: TextView = view.findViewById(R.id.channelName)
        val favoriteButton: ImageButton = view.findViewById(R.id.channelFavorite)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChannelViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_channel, parent, false)
        return ChannelViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChannelViewHolder, position: Int) {
        val channel = channels[position]
        holder.number.text = channel.number.toString()
        holder.name.text = channel.name

        val isSelected = position == selectedPosition
        holder.row.isSelected = isSelected
        holder.number.isSelected = isSelected
        holder.name.isSelected = isSelected

        holder.favoriteButton.setImageResource(
            if (isFavorite(channel)) android.R.drawable.btn_star_big_on
            else android.R.drawable.btn_star_big_off
        )
        holder.favoriteButton.setOnClickListener {
            onFavoriteToggle(channel)
            notifyItemChanged(holder.bindingAdapterPosition)
        }

        holder.row.setOnClickListener {
            val previous = selectedPosition
            selectedPosition = holder.bindingAdapterPosition
            notifyItemChanged(previous)
            notifyItemChanged(selectedPosition)
            onChannelClick(channel)
        }
    }

    override fun getItemCount(): Int = channels.size
}
