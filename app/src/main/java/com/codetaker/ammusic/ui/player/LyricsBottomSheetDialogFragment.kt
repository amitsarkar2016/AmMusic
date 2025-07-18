package com.codetaker.ammusic.ui.player

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.RecyclerView
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.BottomSheetLyricsBinding
import com.codetaker.ammusic.utils.AudioMetadataHelper
import com.codetaker.ammusic.utils.LyricLine
import com.codetaker.ammusic.utils.LyricsParser
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.color.MaterialColors
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@AndroidEntryPoint
class LyricsBottomSheetDialogFragment : BottomSheetDialogFragment() {

    private var _binding: BottomSheetLyricsBinding? = null
    private val binding get() = _binding!!

    private val playerViewModel: PlayerViewModel by activityViewModels()
    private val lyricsAdapter = LyricsAdapter()
    private var currentLines: List<LyricLine> = emptyList()
    private var isSynced = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = BottomSheetLyricsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.lyricsRecyclerView.adapter = lyricsAdapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    playerViewModel.currentSong.collect { song ->
                        song ?: return@collect
                        binding.lyricsSongTitle.text = song.title
                        val parsed = withContext(Dispatchers.IO) {
                            AudioMetadataHelper.extractLyrics(song.filePath)
                        }
                        currentLines = parsed?.lines.orEmpty()
                        isSynced = parsed?.isSynced == true
                        lyricsAdapter.submitLines(currentLines)
                        binding.lyricsEmptyText.isVisible = currentLines.isEmpty()
                        binding.lyricsRecyclerView.isVisible = currentLines.isNotEmpty()
                    }
                }
                launch {
                    playerViewModel.progress.collect { positionMs ->
                        if (isSynced && currentLines.isNotEmpty()) {
                            val active = LyricsParser.findActiveLineIndex(currentLines, positionMs)
                            if (lyricsAdapter.setActiveIndex(active) && active >= 0) {
                                binding.lyricsRecyclerView.smoothScrollToPosition(active)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class LyricsAdapter : RecyclerView.Adapter<LyricsAdapter.LineViewHolder>() {
        private var items: List<LyricLine> = emptyList()
        private var activeIndex: Int = -1

        fun submitLines(lines: List<LyricLine>) {
            items = lines
            activeIndex = -1
            notifyDataSetChanged()
        }

        fun setActiveIndex(index: Int): Boolean {
            if (index == activeIndex) return false
            val old = activeIndex
            activeIndex = index
            if (old >= 0) notifyItemChanged(old)
            if (index >= 0) notifyItemChanged(index)
            return true
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LineViewHolder {
            val tv = TextView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(16, 14, 16, 14)
                textSize = 15f
            }
            return LineViewHolder(tv)
        }

        override fun onBindViewHolder(holder: LineViewHolder, position: Int) {
            val isActive = position == activeIndex
            val tv = holder.textView
            tv.text = items[position].text
            tv.setTypeface(null, if (isActive) Typeface.BOLD else Typeface.NORMAL)
            val color = if (isActive) {
                ContextCompat.getColor(tv.context, R.color.mainColor)
            } else {
                MaterialColors.getColor(tv, com.google.android.material.R.attr.colorOnSurface)
            }
            tv.setTextColor(color)
        }

        override fun getItemCount(): Int = items.size

        class LineViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)
    }
}
