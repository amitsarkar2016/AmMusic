package com.codetaker.ammusic.ui.player

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.ItemQueueSongBinding
import com.codetaker.ammusic.models.Song
import com.google.android.material.color.MaterialColors

class QueueAdapter(
    private val onItemClick: (Int) -> Unit,
    private val onRemoveClick: (Int) -> Unit,
) : RecyclerView.Adapter<QueueAdapter.QueueViewHolder>() {

    private var songs: List<Song> = emptyList()
    private var currentIndex: Int = -1

    fun submitQueue(items: List<Song>, activeIndex: Int) {
        songs = items
        currentIndex = activeIndex
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QueueViewHolder {
        val binding = ItemQueueSongBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return QueueViewHolder(binding)
    }

    override fun onBindViewHolder(holder: QueueViewHolder, position: Int) {
        holder.bind(songs[position], position == currentIndex, songs.size > 1)
    }

    override fun getItemCount(): Int = songs.size

    inner class QueueViewHolder(
        private val binding: ItemQueueSongBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(song: Song, isCurrent: Boolean, canRemove: Boolean) {
            binding.queueSongTitle.text = song.title
            binding.queueSongArtist.text = song.artist

            val context = binding.root.context
            val titleColor = if (isCurrent) {
                ContextCompat.getColor(context, R.color.mainColor)
            } else {
                MaterialColors.getColor(
                    binding.root,
                    com.google.android.material.R.attr.colorOnSurface
                )
            }
            binding.queueSongTitle.setTextColor(titleColor)
            binding.queueSongTitle.setTypeface(
                null,
                if (isCurrent) Typeface.BOLD else Typeface.NORMAL
            )
            binding.queueRemoveBtn.isVisible = canRemove

            binding.root.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) onItemClick(pos)
            }
            binding.queueRemoveBtn.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) onRemoveClick(pos)
            }
        }
    }
}
