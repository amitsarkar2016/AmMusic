package com.codetaker.ammusic.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.ItemSongGroupBinding
import com.codetaker.ammusic.utils.AudioMetadataHelper
import com.codetaker.ammusic.utils.SongGroup

class GroupListAdapter(
    private val onGroupClick: (SongGroup) -> Unit,
) : ListAdapter<SongGroup, GroupListAdapter.GroupViewHolder>(DIFF) {

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<SongGroup>() {
            override fun areItemsTheSame(oldItem: SongGroup, newItem: SongGroup): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: SongGroup, newItem: SongGroup): Boolean =
                oldItem == newItem
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GroupViewHolder {
        val binding = ItemSongGroupBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return GroupViewHolder(binding)
    }

    override fun onBindViewHolder(holder: GroupViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class GroupViewHolder(
        private val binding: ItemSongGroupBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(group: SongGroup) {
            binding.groupTitle.text = group.title
            binding.groupSubtitle.text = group.subtitle
            val firstSong = group.songs.firstOrNull()
            if (firstSong != null) {
                AudioMetadataHelper.loadSongArtwork(binding.groupArtwork, firstSong, 14f)
            } else {
                binding.groupArtwork.setImageResource(R.drawable.logo)
            }
            binding.root.setOnClickListener {
                onGroupClick(group)
            }
        }
    }
}
