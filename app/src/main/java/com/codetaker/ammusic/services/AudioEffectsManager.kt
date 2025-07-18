package com.codetaker.ammusic.services

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer

data class EqualizerBandInfo(
    val index: Short,
    val centerFreqHz: Int,
    val minLevelMb: Short,
    val maxLevelMb: Short,
    val currentLevelMb: Short,
)

data class EqualizerSnapshot(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val presets: List<String> = emptyList(),
    val selectedPreset: Int = 0,
    val bands: List<EqualizerBandInfo> = emptyList(),
    val bassStrength: Int = 0,
)

class AudioEffectsManager {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = 0

    private var enabled: Boolean = false
    private var selectedPreset: Int = 0
    private var bassStrength: Int = 0

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        release()
        attachedSessionId = audioSessionId
        runCatching {
            equalizer = Equalizer(0, audioSessionId)
            bassBoost = BassBoost(0, audioSessionId)
            applyState()
        }.onFailure {
            release()
        }
    }

    fun configure(enabled: Boolean, presetIndex: Int, bassStrength: Int) {
        this.enabled = enabled
        this.selectedPreset = presetIndex.coerceAtLeast(0)
        this.bassStrength = bassStrength.coerceIn(0, 1000)
        applyState()
    }

    fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
        applyState()
    }

    fun usePreset(presetIndex: Int) {
        this.selectedPreset = presetIndex.coerceAtLeast(0)
        runCatching {
            val eq = equalizer ?: return
            if (selectedPreset < eq.numberOfPresets) {
                eq.usePreset(selectedPreset.toShort())
            }
        }
    }

    fun setBandLevel(band: Short, levelMb: Short) {
        runCatching {
            equalizer?.setBandLevel(band, levelMb)
        }
    }

    fun setBassStrength(strength: Int) {
        this.bassStrength = strength.coerceIn(0, 1000)
        runCatching {
            val boost = bassBoost ?: return
            if (boost.strengthSupported) {
                boost.setStrength(this.bassStrength.toShort())
            }
        }
    }

    fun getSnapshot(): EqualizerSnapshot {
        val eq = equalizer ?: return EqualizerSnapshot(
            isSupported = false,
            isEnabled = enabled,
            selectedPreset = selectedPreset,
            bassStrength = bassStrength
        )
        return runCatching {
            val presets = (0 until eq.numberOfPresets).map { idx ->
                eq.getPresetName(idx.toShort())
            }
            val range = eq.bandLevelRange
            val minMb = range[0]
            val maxMb = range[1]
            val bands = (0 until eq.numberOfBands).map { idx ->
                val band = idx.toShort()
                EqualizerBandInfo(
                    index = band,
                    centerFreqHz = eq.getCenterFreq(band) / 1000,
                    minLevelMb = minMb,
                    maxLevelMb = maxMb,
                    currentLevelMb = eq.getBandLevel(band)
                )
            }
            EqualizerSnapshot(
                isSupported = true,
                isEnabled = enabled,
                presets = presets,
                selectedPreset = selectedPreset.coerceIn(0, (presets.size - 1).coerceAtLeast(0)),
                bands = bands,
                bassStrength = bassStrength
            )
        }.getOrElse {
            EqualizerSnapshot(isSupported = false)
        }
    }

    private fun applyState() {
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = enabled
                if (selectedPreset < eq.numberOfPresets) {
                    eq.usePreset(selectedPreset.toShort())
                }
            }
            bassBoost?.let { boost ->
                boost.enabled = enabled && bassStrength > 0
                if (boost.strengthSupported) {
                    boost.setStrength(bassStrength.toShort())
                }
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        attachedSessionId = 0
    }
}
