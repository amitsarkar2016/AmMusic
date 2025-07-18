package com.codetaker.ammusic.ui.player

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.ItemQueueSongBinding
import com.codetaker.ammusic.models.Song
import com.google.android.material.color.MaterialColors
import java.util.Collections

class QueueAdapter(
    private val onItemClick: (Int) -> Unit,
    private val onRemoveClick: (Int) -> Unit,
    private val onStartDrag: (RecyclerView.ViewHolder) -> Unit,
) : RecyclerView.Adapter<QueueAdapter.QueueViewHolder>() {

    private var songs: MutableList<Song> = mutableListOf()
    private var currentIndex: Int = -1

    fun submitQueue(items: List<Song>, activeIndex: Int) {
        songs = items.toMutableList()
        currentIndex = activeIndex
        notifyDataSetChanged()
    }

    fun onItemMoved(fromPosition: Int, toPosition: Int) {
        if (fromPosition !in songs.indices || toPosition !in songs.indices) return
        if (fromPosition < toPosition) {
            for (i in fromPosition until toPosition) {
                Collections.swap(songs, i, i + 1)
            }
        } else {
            for (i in fromPosition downTo toPosition + 1) {
                Collections.swap(songs, i, i - 1)
            }
        }
        currentIndex = when (currentIndex) {
            fromPosition -> toPosition
            in (toPosition until fromPosition) -> currentIndex + 1
            in (fromPosition + 1..toPosition) -> currentIndex - 1
            else -> currentIndex
        }
        notifyItemMoved(fromPosition, toPosition)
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

        @SuppressLint("ClickableViewAccessibility")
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

            binding.queueDragHandle.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    onStartDrag(this)
                }
                false
            }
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
