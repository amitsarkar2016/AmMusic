package com.codetaker.ammusic.ui.player

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import com.codetaker.ammusic.databinding.BottomSheetEqualizerBinding
import com.codetaker.ammusic.services.EqualizerBandInfo
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class EqualizerBottomSheetDialogFragment : BottomSheetDialogFragment() {

    private var _binding: BottomSheetEqualizerBinding? = null
    private val binding get() = _binding!!

    private val playerViewModel: PlayerViewModel by activityViewModels()
    private var suppressSpinnerCallback = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = BottomSheetEqualizerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val snapshot = playerViewModel.getEqualizerSnapshot()
        binding.eqUnsupportedText.isVisible = !snapshot.isSupported
        binding.eqControlsContainer.isVisible = snapshot.isSupported
        binding.eqSwitch.isEnabled = snapshot.isSupported
        binding.eqSwitch.isChecked = snapshot.isEnabled

        if (!snapshot.isSupported) return

        binding.eqSwitch.setOnCheckedChangeListener { _, isChecked ->
            playerViewModel.setEqualizerEnabled(isChecked)
        }

        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            snapshot.presets
        )
        suppressSpinnerCallback = true
        binding.eqPresetSpinner.adapter = adapter
        binding.eqPresetSpinner.setSelection(snapshot.selectedPreset, false)
        suppressSpinnerCallback = false

        binding.eqPresetSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                itemView: View?,
                position: Int,
                id: Long,
            ) {
                if (suppressSpinnerCallback) return
                playerViewModel.selectEqualizerPreset(position)
                renderBands(playerViewModel.getEqualizerSnapshot().bands)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        renderBands(snapshot.bands)

        binding.bassBoostSeekBar.progress = snapshot.bassStrength
        binding.bassBoostSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) playerViewModel.setBassBoostStrength(progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    private fun renderBands(bands: List<EqualizerBandInfo>) {
        binding.eqBandsContainer.removeAllViews()
        val context = requireContext()
        for (band in bands) {
            val label = TextView(context).apply {
                text = if (band.centerFreqHz >= 1000) {
                    "${band.centerFreqHz / 1000} kHz"
                } else {
                    "${band.centerFreqHz} Hz"
                }
            }
            val range = (band.maxLevelMb - band.minLevelMb).coerceAtLeast(1)
            val seekBar = SeekBar(context).apply {
                max = range
                progress = (band.currentLevelMb - band.minLevelMb).coerceIn(0, range)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 16
                }
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                        sb: SeekBar?,
                        progress: Int,
                        fromUser: Boolean,
                    ) {
                        if (fromUser) {
                            val levelMb = (band.minLevelMb + progress).toShort()
                            playerViewModel.setEqualizerBandLevel(band.index, levelMb)
                        }
                    }

                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }
            binding.eqBandsContainer.addView(label)
            binding.eqBandsContainer.addView(seekBar)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
