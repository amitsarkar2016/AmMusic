package com.codetaker.ammusic.ui.settings

import android.os.Bundle
import android.view.View
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.FragmentSettingsBinding
import com.codetaker.ammusic.ui.player.EqualizerBottomSheetDialogFragment
import com.codetaker.ammusic.utils.PreferencesManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SettingsViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSettingsBinding.bind(view)

        observeSettings()
        setupListeners()
    }

    private fun observeSettings() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.themeMode.collect { mode ->
                        val label = when (mode) {
                            PreferencesManager.THEME_LIGHT -> getString(R.string.theme_light)
                            PreferencesManager.THEME_DARK -> getString(R.string.theme_dark)
                            else -> getString(R.string.theme_system)
                        }
                        binding.themeBtn.text = "${getString(R.string.theme_mode)}: $label"
                    }
                }
                launch {
                    viewModel.minDurationSec.collect { sec ->
                        binding.minDurationBtn.text =
                            "${getString(R.string.min_track_duration)}: ${sec}s"
                    }
                }
                launch {
                    viewModel.excludedFolders.collect { folders ->
                        binding.excludedFoldersBtn.text =
                            "${getString(R.string.excluded_folders)} (${folders.size})"
                    }
                }
                launch {
                    viewModel.showMiniProgress.collect { show ->
                        if (binding.miniProgressSwitch.isChecked != show) {
                            binding.miniProgressSwitch.isChecked = show
                        }
                    }
                }
                launch {
                    viewModel.autoResumeHeadset.collect { enabled ->
                        if (binding.headsetResumeSwitch.isChecked != enabled) {
                            binding.headsetResumeSwitch.isChecked = enabled
                        }
                    }
                }
            }
        }
    }

    private fun setupListeners() {
        binding.backBtn.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
        binding.themeBtn.setOnClickListener { showThemeDialog() }
        binding.minDurationBtn.setOnClickListener { showMinDurationDialog() }
        binding.excludedFoldersBtn.setOnClickListener { showExcludedFoldersDialog() }
        binding.openEqualizerBtn.setOnClickListener {
            EqualizerBottomSheetDialogFragment().show(childFragmentManager, "EqualizerSheet")
        }
        binding.miniProgressSwitch.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setShowMiniProgress(isChecked)
        }
        binding.headsetResumeSwitch.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setAutoResumeHeadset(isChecked)
        }
    }

    private fun showThemeDialog() {
        val modes = arrayOf(
            PreferencesManager.THEME_SYSTEM,
            PreferencesManager.THEME_LIGHT,
            PreferencesManager.THEME_DARK
        )
        val labels = arrayOf(
            getString(R.string.theme_system),
            getString(R.string.theme_light),
            getString(R.string.theme_dark)
        )
        val current = modes.indexOf(viewModel.themeMode.value).coerceAtLeast(0)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.theme_mode)
            .setSingleChoiceItems(labels, current) { dialog, which ->
                viewModel.setThemeMode(modes[which])
                dialog.dismiss()
            }
            .show()
    }

    private fun showMinDurationDialog() {
        val values = intArrayOf(0, 10, 30, 60)
        val labels = arrayOf("0s (All audio)", "10s", "30s", "60s")
        val current = values.indexOf(viewModel.minDurationSec.value).coerceAtLeast(1)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.min_track_duration)
            .setSingleChoiceItems(labels, current) { dialog, which ->
                viewModel.setMinDurationSec(values[which])
                dialog.dismiss()
            }
            .show()
    }

    private fun showExcludedFoldersDialog() {
        val folders = viewModel.excludedFolders.value.toList().sorted()
        val items = (folders + "+ ${getString(R.string.add_excluded_folder)}").toTypedArray()
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.excluded_folders)
            .setItems(items) { _, which ->
                if (which == folders.size) {
                    showAddExcludedFolderDialog()
                } else {
                    viewModel.removeExcludedFolder(folders[which])
                }
            }
            .show()
    }

    private fun showAddExcludedFolderDialog() {
        val input = EditText(requireContext()).apply {
            hint = getString(R.string.folder_path_hint)
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.add_excluded_folder)
            .setView(input)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                viewModel.addExcludedFolder(input.text.toString())
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
