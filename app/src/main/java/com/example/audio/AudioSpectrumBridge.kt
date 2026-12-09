package com.example.audio

import com.example.domain.model.ProgressBarSkin
import com.example.domain.model.SpectrumSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AudioSpectrumBridge {
    private val _spectrum = MutableStateFlow(SpectrumSnapshot())
    val spectrum: StateFlow<SpectrumSnapshot> = _spectrum.asStateFlow()

    @Volatile
    var widgetTitle: String = "Wavu"

    @Volatile
    var widgetArtist: String = "Tap to play music"

    @Volatile
    var widgetIsPlaying: Boolean = false

    @Volatile
    var widgetProgress: Float = 0f

    @Volatile
    var widgetSkin: ProgressBarSkin = ProgressBarSkin.SAKURA_RUN

    fun updateSpectrum(snapshot: SpectrumSnapshot) {
        _spectrum.value = snapshot
    }
}
