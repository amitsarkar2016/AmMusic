package com.codetaker.ammusic.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.SongItemBinding
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.utils.AudioMetadataHelper
import com.google.android.material.color.MaterialColors

class SongListAdapter(
    private val songListCallBack: SongListCallBack,
    private val onSelectionChanged: ((Int) -> Unit)? = null,
) : ListAdapter<Song, SongListAdapter.ViewHolder>(diffUtil) {

    private var selectionMode = false
    private val selectedPaths = LinkedHashSet<String>()

    companion object {
        private val diffUtil = object : DiffUtil.ItemCallback<Song>() {
            override fun areItemsTheSame(oldItem: Song, newItem: Song): Boolean {
                return oldItem.filePath == newItem.filePath
            }

            override fun areContentsTheSame(oldItem: Song, newItem: Song): Boolean {
                return oldItem == newItem
            }
        }
    }

    fun isInSelectionMode(): Boolean = selectionMode

    fun enterSelectionMode(initialSong: Song) {
        selectionMode = true
        selectedPaths.clear()
        selectedPaths.add(initialSong.filePath)
        notifyDataSetChanged()
        onSelectionChanged?.invoke(selectedPaths.size)
    }

    fun exitSelectionMode() {
        selectionMode = false
        selectedPaths.clear()
        notifyDataSetChanged()
        onSelectionChanged?.invoke(0)
    }

    fun selectAll() {
        selectionMode = true
        selectedPaths.clear()
        currentList.forEach { selectedPaths.add(it.filePath) }
        notifyDataSetChanged()
        onSelectionChanged?.invoke(selectedPaths.size)
    }

    fun getSelectedSongs(): List<Song> = currentList.filter { it.filePath in selectedPaths }

    private fun toggleSelection(song: Song) {
        if (!selectedPaths.add(song.filePath)) {
            selectedPaths.remove(song.filePath)
        }
        if (selectedPaths.isEmpty()) {
            exitSelectionMode()
        } else {
            notifyDataSetChanged()
            onSelectionChanged?.invoke(selectedPaths.size)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(
            SongItemBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
        )
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: SongItemBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Song) {
            binding.songName.text = item.title
            binding.albumName.text = item.artist

            val isSelected = selectionMode && item.filePath in selectedPaths
            val rowBg = if (isSelected) {
                ContextCompat.getColor(binding.root.context, R.color.secondColor)
            } else {
                MaterialColors.getColor(
                    binding.root,
                    com.google.android.material.R.attr.colorSurface
                )
            }
            binding.root.getChildAt(0)?.setBackgroundColor(rowBg)

            AudioMetadataHelper.loadSongArtwork(binding.companyImage, item, 16f)

            binding.root.setOnClickListener {
                if (selectionMode) {
                    toggleSelection(item)
                } else {
                    songListCallBack.onClick(item)
                }
            }
            binding.root.setOnLongClickListener {
                if (selectionMode) {
                    toggleSelection(item)
                } else {
                    songListCallBack.onLongClick(item)
                }
                true
            }
        }
    }
}
