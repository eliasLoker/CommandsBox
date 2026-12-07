package com.magictools.commandsBox.commonpresentation.ui.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.magictools.commandsBox.commonpresentation.utils.AppMainDispatcher
import com.magictools.commandsBox.commonpresentation.utils.createViewModelSavedStateHandle
import com.magictools.commandsbox.data.ThemePreference
import com.magictools.commandsbox.data.ThemePreferences
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

@AssistedInject
class SettingsViewModel(
    @Assisted savedStateHandle: SavedStateHandle,
    private val themePreferences: ThemePreferences
) : ViewModel() {

    private val orbit = object : OrbitContainerHost<SettingsViewState, SettingsViewState, SettingsAction> {
        override val container: OrbitContainer<SettingsViewState, SettingsViewState, SettingsAction> =
            this@SettingsViewModel.orbitContainer<SettingsViewState, SettingsAction>(
                initialState = SettingsViewState(selectedTheme = themePreferences.selectedTheme.value),
                savedStateHandle = savedStateHandle,
                serializer = SettingsViewState.serializer(),
                buildSettings = {
                    eventLoopDispatcher = { AppMainDispatcher }
                    intentLaunchingDispatcher = { AppMainDispatcher }
                }
            )
    }

    val viewState: StateFlow<SettingsViewState> = orbit.container.stateFlow

    val action: Flow<SettingsAction> = orbit.container.sideEffectFlow

    val onNewEvent: (SettingsEvent) -> Unit = { event ->
        when (event) {
            OnBackClicked -> orbit.intent {
                postSideEffect(SettingsAction.NavigateBack)
            }

            is OnThemeChanged -> {
                val theme = when {
                    event.isDark -> ThemePreference.DARK
                    else -> ThemePreference.LIGHT
                }
                themePreferences.setTheme(theme)
                orbit.intent {
                    reduce {
                        state.copy(selectedTheme = theme)
                    }
                }
            }
        }
    }

    init {
        viewModelScope.launch {
            orbit.container.stateFlow.collect { }
        }

        viewModelScope.launch(AppMainDispatcher) {
            themePreferences.selectedTheme.collect { selectedTheme ->
                orbit.intent {
                    reduce {
                        state.copy(selectedTheme = selectedTheme)
                    }
                }
            }
        }
    }

    @AssistedFactory
    @ViewModelAssistedFactoryKey(SettingsViewModel::class)
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ViewModelAssistedFactory {
        override fun create(extras: CreationExtras): SettingsViewModel =
            create(createViewModelSavedStateHandle(extras))

        fun create(@Assisted savedStateHandle: SavedStateHandle): SettingsViewModel
    }
}
