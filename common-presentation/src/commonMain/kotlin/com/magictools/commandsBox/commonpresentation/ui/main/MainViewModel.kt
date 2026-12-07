package com.magictools.commandsBox.commonpresentation.ui.main

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.magictools.commandsBox.commonpresentation.model.ToastState
import com.magictools.commandsBox.commonpresentation.utils.AppMainDispatcher
import com.magictools.commandsBox.commonpresentation.utils.createViewModelSavedStateHandle
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

@AssistedInject
class MainViewModel(
    @Assisted savedStateHandle: SavedStateHandle,
    mainToastEvents: MainToastEvents
) : ViewModel() {

    private val orbit = object : OrbitContainerHost<MainViewState, MainViewState, Nothing> {
        override val container: OrbitContainer<MainViewState, MainViewState, Nothing> =
            this@MainViewModel.orbitContainer<MainViewState, Nothing>(
                initialState = MainViewState(),
                savedStateHandle = savedStateHandle,
                serializer = MainViewState.serializer(),
                buildSettings = {
                    eventLoopDispatcher = { AppMainDispatcher }
                    intentLaunchingDispatcher = { AppMainDispatcher }
                }
            )
    }

    val viewState: StateFlow<MainViewState> = orbit.container.stateFlow

    val onNewEvent: (MainEvent) -> Unit = { event ->
        when (event) {
            OnToastDismissed -> orbit.intent {
                reduce {
                    state.copy(toastState = state.toastState.copy(isVisible = false))
                }
            }
        }
    }

    init {
        viewModelScope.launch {
            orbit.container.stateFlow.collect { }
        }

        mainToastEvents.observe().onEach { data ->
            orbit.intent {
                reduce {
                    state.copy(toastState = ToastState(data = data, isVisible = true))
                }
            }
        }.launchIn(viewModelScope)
    }

    @AssistedFactory
    @ViewModelAssistedFactoryKey(MainViewModel::class)
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ViewModelAssistedFactory {
        override fun create(extras: CreationExtras): MainViewModel =
            create(createViewModelSavedStateHandle(extras))

        fun create(@Assisted savedStateHandle: SavedStateHandle): MainViewModel
    }
}
