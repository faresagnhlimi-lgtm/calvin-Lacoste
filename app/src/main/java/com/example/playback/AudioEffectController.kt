package com.example.playback

import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.example.data.model.EqualizerBandUi
import com.example.data.model.EqualizerUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Manages real Android AudioEffect hardware equalizer, bass boost, and virtualizer
 * bound to the active Media3 ExoPlayer audio session ID.
 * Queries supported effect UUIDs before instantiation so unsupported effects never
 * trigger AudioFlinger initialization errors.
 */
class AudioEffectController {

    private var pendingSessionId: Int = 0
    private var attachedSessionId: Int = 0
    private var effectsRequested: Boolean = false
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private val supportedEffectTypes: Set<UUID> by lazy {
        runCatching {
            AudioEffect.queryEffects()
                ?.mapNotNull { it.type }
                ?.toSet()
                .orEmpty()
        }.getOrDefault(emptySet())
    }
    private val failedEffectTypes: MutableSet<UUID> = mutableSetOf()

    private val _state = MutableStateFlow(EqualizerUiState())
    val state: StateFlow<EqualizerUiState> = _state.asStateFlow()

    fun attachToSession(sessionId: Int) {
        if (sessionId <= 0) {
            pendingSessionId = 0
            release()
            return
        }
        pendingSessionId = sessionId
        if (sessionId == attachedSessionId && equalizer != null) {
            return
        }
        // Only initialize native DSP AudioEffects once the user opens or enables Equalizer.
        if (effectsRequested || _state.value.isEnabled) {
            attachNow(sessionId)
        }
    }

    fun ensureAttached() {
        effectsRequested = true
        val sessionId = pendingSessionId
        if (sessionId > 0 && (sessionId != attachedSessionId || equalizer == null)) {
            attachNow(sessionId)
        }
    }

    private fun attachNow(sessionId: Int) {
        release()
        attachedSessionId = sessionId

        val supportsEq = AudioEffect.EFFECT_TYPE_EQUALIZER in supportedEffectTypes &&
            AudioEffect.EFFECT_TYPE_EQUALIZER !in failedEffectTypes
        val supportsBassBoost = AudioEffect.EFFECT_TYPE_BASS_BOOST in supportedEffectTypes &&
            AudioEffect.EFFECT_TYPE_BASS_BOOST !in failedEffectTypes
        val supportsVirtualizer = AudioEffect.EFFECT_TYPE_VIRTUALIZER in supportedEffectTypes &&
            AudioEffect.EFFECT_TYPE_VIRTUALIZER !in failedEffectTypes

        val eq = if (supportsEq) {
            runCatching {
                Equalizer(0, sessionId).apply { enabled = _state.value.isEnabled }
            }.onFailure {
                failedEffectTypes.add(AudioEffect.EFFECT_TYPE_EQUALIZER)
            }.getOrNull()
        } else null

        if (eq == null) {
            _state.value = EqualizerUiState(isSupported = false, isAttached = true)
            return
        }

        equalizer = eq
        bassBoost = if (supportsBassBoost) {
            runCatching {
                BassBoost(0, sessionId).apply {
                    enabled = _state.value.isEnabled
                    if (strengthSupported) setStrength(_state.value.bassBoostStrength.toShort())
                }
            }.onFailure {
                failedEffectTypes.add(AudioEffect.EFFECT_TYPE_BASS_BOOST)
            }.getOrNull()
        } else null

        virtualizer = if (supportsVirtualizer) {
            runCatching {
                Virtualizer(0, sessionId).apply {
                    enabled = _state.value.isEnabled
                    if (strengthSupported) setStrength(_state.value.virtualizerStrength.toShort())
                }
            }.onFailure {
                failedEffectTypes.add(AudioEffect.EFFECT_TYPE_VIRTUALIZER)
            }.getOrNull()
        } else null

        refreshState(eq)
    }

    fun setEnabled(enabled: Boolean) {
        if (enabled) ensureAttached()
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled }
        runCatching { virtualizer?.enabled = enabled }
        _state.value = _state.value.copy(isEnabled = enabled)
    }

    fun setBandLevel(bandIndex: Short, levelMb: Short) {
        val eq = equalizer ?: return
        runCatching {
            val range = eq.bandLevelRange
            val clamped = levelMb.toInt().coerceIn(range[0].toInt(), range[1].toInt()).toShort()
            eq.setBandLevel(bandIndex, clamped)
            refreshState(eq, selectedPreset = -1)
        }
    }

    fun applyPreset(presetIndex: Int) {
        val eq = equalizer ?: return
        runCatching {
            if (presetIndex in 0 until eq.numberOfPresets.toInt()) {
                eq.usePreset(presetIndex.toShort())
                refreshState(eq, selectedPreset = presetIndex)
            }
        }
    }

    fun resetFlat() {
        val eq = equalizer ?: return
        runCatching {
            val count = eq.numberOfBands.toInt()
            for (i in 0 until count) {
                eq.setBandLevel(i.toShort(), 0)
            }
            setBassBoost(0)
            setVirtualizer(0)
            refreshState(eq, selectedPreset = -1)
        }
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.takeIf { it.strengthSupported }?.setStrength(clamped.toShort())
        }
        _state.value = _state.value.copy(bassBoostStrength = clamped)
    }

    fun setVirtualizer(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            virtualizer?.takeIf { it.strengthSupported }?.setStrength(clamped.toShort())
        }
        _state.value = _state.value.copy(virtualizerStrength = clamped)
    }

    private fun refreshState(eq: Equalizer, selectedPreset: Int = _state.value.selectedPresetIndex) {
        val range = runCatching { eq.bandLevelRange }.getOrNull() ?: shortArrayOf(-1500, 1500)
        val bandCount = runCatching { eq.numberOfBands.toInt() }.getOrDefault(0)
        val bands = (0 until bandCount).mapNotNull { i ->
            runCatching {
                val idx = i.toShort()
                EqualizerBandUi(
                    index = idx,
                    centerFreqHz = eq.getCenterFreq(idx) / 1000,
                    levelMb = eq.getBandLevel(idx),
                    minLevelMb = range[0],
                    maxLevelMb = range[1]
                )
            }.getOrNull()
        }
        val presetCount = runCatching { eq.numberOfPresets.toInt() }.getOrDefault(0)
        val presets = (0 until presetCount).mapNotNull { i ->
            runCatching { eq.getPresetName(i.toShort()) }.getOrNull()
        }

        _state.value = _state.value.copy(
            isSupported = bands.isNotEmpty(),
            isAttached = true,
            isEnabled = runCatching { eq.enabled }.getOrDefault(_state.value.isEnabled),
            bands = bands,
            presets = presets,
            selectedPresetIndex = selectedPreset
        )
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        attachedSessionId = 0
        _state.value = _state.value.copy(isAttached = false)
    }
}
