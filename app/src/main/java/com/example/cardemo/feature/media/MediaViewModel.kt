package com.example.cardemo.feature.media

import com.example.cardemo.core.mvi.MviViewModel
import com.example.cardemo.core.mvi.UiIntent
import com.example.cardemo.core.mvi.UiState
import com.example.cardemo.data.audio.AudioRepository
import com.example.cardemo.data.media.MediaClient
import com.example.cardemo.data.media.MediaClientState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

data class MediaState(
    val player: MediaClientState = MediaClientState(),
    val focusLog: List<String> = emptyList(),
    val outputDevices: List<String> = emptyList(),
) : UiState

sealed interface MediaIntent : UiIntent {
    data object PlayPause : MediaIntent
    data object Next : MediaIntent
    data object Previous : MediaIntent
    data class PlayItem(val mediaId: String) : MediaIntent
    data object SimulateNavigationPrompt : MediaIntent
}


@HiltViewModel
class MediaViewModel @Inject constructor(
    private val client: MediaClient,
    private val audio: AudioRepository,
) : MviViewModel<MediaState, MediaIntent, Nothing>(MediaState(outputDevices = audio.outputDevices())) {

    init {
        client.connect()
        client.state.reduceInto { copy(player = it) }
        audio.focusLog.reduceInto { copy(focusLog = it) }
    }

    override fun onIntent(intent: MediaIntent) {
        when (intent) {
            MediaIntent.PlayPause -> client.playPause()
            MediaIntent.Next -> client.next()
            MediaIntent.Previous -> client.previous()
            is MediaIntent.PlayItem -> client.play(intent.mediaId)
            MediaIntent.SimulateNavigationPrompt -> audio.playNavigationPrompt()
        }
    }

    override fun onCleared() {
        client.disconnect()
        super.onCleared()
    }
}
