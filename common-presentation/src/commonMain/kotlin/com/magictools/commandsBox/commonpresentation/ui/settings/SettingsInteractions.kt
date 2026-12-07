package com.magictools.commandsBox.commonpresentation.ui.settings

sealed interface SettingsAction {
    data object NavigateBack : SettingsAction
}

sealed interface SettingsEvent
data object OnBackClicked : SettingsEvent
class OnThemeChanged(val isDark: Boolean) : SettingsEvent
