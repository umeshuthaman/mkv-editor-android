package com.mkveditor.app

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class TrackAdapter(
    private val tracks: List<TrackInfo>,
    private val onTrackClick: (TrackInfo) -> Unit
) : RecyclerView.Adapter<TrackAdapter.TrackViewHolder>() {
    
    inner class TrackViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val trackIcon: ImageView = view.findViewById(R.id.trackIcon)
        val trackTitle: TextView = view.findViewById(R.id.trackTitle)
        val trackInfo: TextView = view.findViewById(R.id.trackInfo)
        val defaultBadge: TextView = view.findViewById(R.id.defaultBadge)
        
        init {
            view.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onTrackClick(tracks[position])
                }
            }
        }
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TrackViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_track, parent, false)
        return TrackViewHolder(view)
    }
    
    override fun onBindViewHolder(holder: TrackViewHolder, position: Int) {
        val track = tracks[position]
        
        // Set icon based on track type
        val iconRes = when (track.type) {
            1 -> R.drawable.ic_video
            2 -> R.drawable.ic_audio
            17 -> R.drawable.ic_subtitle
            else -> R.drawable.ic_unknown
        }
        holder.trackIcon.setImageResource(iconRes)
        
        // Set title
        val title = if (track.name.isNotEmpty()) {
            "${track.typeName}: ${track.name}"
        } else {
            "${track.typeName} Track #${track.number}"
        }
        holder.trackTitle.text = title
        
        // Set info
        val info = buildString {
            append("Codec: ${track.codecId}")
            if (track.language.isNotEmpty() && track.language != "und") {
                append(" • Language: ${track.language}")
            }
        }
        holder.trackInfo.text = info
        
        // Show/hide default badge
        if (track.isDefault) {
            holder.defaultBadge.visibility = View.VISIBLE
        } else {
            holder.defaultBadge.visibility = View.GONE
        }
    }
    
    override fun getItemCount() = tracks.size
}
