package com.magictools.commandsBox.commonpresentation.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.magictools.commandsBox.commonpresentation.model.AddBannerViewState
import com.magictools.commandsBox.commonpresentation.model.CommandState
import com.magictools.commandsBox.commonpresentation.model.InputViewState
import com.magictools.commandsBox.commonpresentation.model.ToastState
import com.magictools.commandsBox.commonpresentation.ui.home.HomeViewState.DeleteCommandDialogState
import com.magictools.commandsBox.commonpresentation.ui.home.HomeViewState.EditTabDialogState
import com.magictools.commandsBox.commonpresentation.ui.main.MainToastEvents
import com.magictools.commandsBox.commonpresentation.utils.AppMainDispatcher
import com.magictools.commandsBox.commonpresentation.utils.CustomClipboardManager
import com.magictools.commandsBox.commonpresentation.utils.createViewModelSavedStateHandle
import com.magictools.commandsBox.commonpresentation.utils.stringprovider.StringProvider
import com.magictools.commandsbox.data.MainRepository
import com.magictools.commandsbox.data.model.TabWithCommandsModel
import com.magictools.commandsbox.resources.Res
import com.magictools.commandsbox.resources.add_command_hint
import com.magictools.commandsbox.resources.add_description_hint
import com.magictools.commandsbox.resources.add_tab_name_hint
import com.magictools.commandsbox.resources.cancel
import com.magictools.commandsbox.resources.command_copy
import com.magictools.commandsbox.resources.commands_delete_subtitle
import com.magictools.commandsbox.resources.commands_delete_title
import com.magictools.commandsbox.resources.common_error
import com.magictools.commandsbox.resources.delete
import com.magictools.commandsbox.resources.edit
import com.magictools.commandsbox.resources.tab_delete_subtitle
import com.magictools.commandsbox.resources.tab_delete_title
import com.magictools.commandsbox.resources.tab_edit_title
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

@AssistedInject
class HomeViewModel(
    @Assisted savedStateHandle: SavedStateHandle,
    private val stringProvider: StringProvider,
    private val mainRepository: MainRepository,
    private val customClipboardManager: CustomClipboardManager,
    private val mainToastEvents: MainToastEvents
) : ViewModel() {

    private val orbit = object : OrbitContainerHost<HomeState, HomeViewState, HomeAction> {
        override val container: OrbitContainer<HomeState, HomeViewState, HomeAction> =
            this@HomeViewModel.orbitContainer<HomeState, HomeViewState, HomeAction>(
                initialState = HomeState(),
                savedStateHandle = savedStateHandle,
                serializer = HomeState.serializer(),
                transformState = { it.ui },
                buildSettings = {
                    eventLoopDispatcher = { AppMainDispatcher }
                    intentLaunchingDispatcher = { AppMainDispatcher }
                }
            )
    }

    val viewState: StateFlow<HomeViewState> = orbit.container.externalStateFlow

    val action: Flow<HomeAction> = orbit.container.sideEffectFlow

    val onNewEvent: (HomeEvent) -> Unit = { event ->
        when (event) {
            OnSettingsClicked -> orbit.intent {
                postSideEffect(HomeAction.NavigateToSettings)
            }

            is OnTabSelected -> orbit.intent {
                val selectedTab = state.initialTabs.find { it.tab.id == event.tabId }
                val commands = selectedTab?.commands?.map {
                    CommandState(
                        id = it.id,
                        isEditMode = false,
                        command = it.text,
                        description = it.description
                    )
                } ?: emptyList()
                reduce {
                    state.copy(
                        ui = state.ui.copy(
                            selectedTabId = event.tabId,
                            addBannerViewState = state.ui.addBannerViewState.copy(
                                selectedTabName = selectedTab?.tab?.name ?: ""
                            ),
                            commands = commands
                        )
                    )
                }
            }

            OnAddBannerExpandIconClicked -> orbit.intent {
                reduce {
                    state.copy(
                        ui = state.ui.copy(
                            addBannerViewState = state.ui.addBannerViewState.copy(
                                isExpanded = !state.ui.addBannerViewState.isExpanded
                            )
                        )
                    )
                }
            }

            is OnTabQueryChange -> orbit.intent {
                reduce {
                    state.copy(
                        ui = state.ui.copy(
                            addBannerViewState = state.ui.addBannerViewState.copy(
                                tabInputViewState = state.ui.addBannerViewState.tabInputViewState.copy(
                                    query = event.text
                                )
                            )
                        )
                    )
                }
            }

            OnAddTabClicked -> orbit.intent {
                val insertResult = mainRepository.insertTab(state.ui.addBannerViewState.tabInputViewState.query)
                if (insertResult.isFailure) showFailureToast()
            }

            is OnCommandQueryChange -> orbit.intent {
                reduce {
                    state.copy(
                        ui = state.ui.copy(
                            addBannerViewState = state.ui.addBannerViewState.copy(
                                commandInputViewState = state.ui.addBannerViewState.commandInputViewState.copy(
                                    query = event.text
                                )
                            )
                        )
                    )
                }
            }

            is OnDescriptionQueryChange -> orbit.intent {
                reduce {
                    state.copy(
                        ui = state.ui.copy(
                            addBannerViewState = state.ui.addBannerViewState.copy(
                                descriptionInputViewState = state.ui.addBannerViewState.descriptionInputViewState.copy(
                                    query = event.text
                                )
                            )
                        )
                    )
                }
            }

            OnAddCommandClicked -> orbit.intent {
                val insertResult = mainRepository.insertCommand(
                    tabId = state.ui.selectedTabId,
                    command = state.ui.addBannerViewState.commandInputViewState.query,
                    description = state.ui.addBannerViewState.descriptionInputViewState.query
                )
                if (insertResult.isFailure) showFailureToast()
            }

            is OnEnableEditClicked -> orbit.intent {
                val commandItem = state.initialTabs
                    .find { it.tab.id == state.ui.selectedTabId }
                    ?.commands
                    ?.find { it.id == event.id }
                    ?: return@intent
                val command = commandItem.text
                val description = commandItem.description
                val commandHint = stringProvider.getString(Res.string.add_command_hint)
                val descriptionHint = stringProvider.getString(Res.string.add_description_hint)
                reduce {
                    state.copy(
                        ui = state.ui.copy(
                            commands = state.ui.commands.map {
                                if (it.id == event.id) {
                                    it.copy(
                                        isEditMode = true,
                                        commandInputViewState = InputViewState(
                                            query = command,
                                            hint = commandHint,
                                            icon = InputViewState.InputIcon.COMMAND,
                                            maxLines = 5,
                                            singleLine = false
                                        ),
                                        descriptionInputViewState = InputViewState(
                                            query = description,
                                            hint = descriptionHint,
                                            icon = InputViewState.InputIcon.DESCRIPTION,
                                            maxLines = 5,
                                            singleLine = false
                                        ),
                                    )
                                } else {
                                    it
                                }
                            }
                        )
                    )
                }
            }

            is OnEditCloseClicked -> orbit.intent {
                reduce {
                    state.copy(
                        ui = state.ui.copy(
                            commands = state.ui.commands.map {
                                if (it.id == event.id) {
                                    it.copy(isEditMode = false)
                                } else {
                                    it
                                }
                            }
                        )
                    )
                }
            }

            is OnEditCommandQueryChange -> orbit.intent {
                reduce {
                    state.copy(
                        ui = state.ui.copy(
                            commands = state.ui.commands.map {
                                if (it.id == event.id) {
                                    it.copy(
                                        commandInputViewState = it.commandInputViewState.copy(
                                            query = event.text,
                                        ),
                                    )
                                } else {
                                    it
                                }
                            }
                        )
                    )
                }
            }

            is OnEditDescriptionQueryChange -> orbit.intent {
                reduce {
                    state.copy(
                        ui = state.ui.copy(
                            commands = state.ui.commands.map {
                                if (it.id == event.id) {
                                    it.copy(
                                        descriptionInputViewState = it.descriptionInputViewState.copy(
                                            query = event.text,
                                        ),
                                    )
                                } else {
                                    it
                                }
                            }
                        )
                    )
                }
            }

            is OnEditApplyClicked -> orbit.intent {
                val command = state.ui.commands.find { it.id == event.id } ?: return@intent
                val newCommand = command.commandInputViewState.query
                val newDescription = command.descriptionInputViewState.query
                val updateResult = mainRepository.updateCommand(
                    id = command.id,
                    command = newCommand,
                    description = newDescription
                )
                if (updateResult.isFailure) showFailureToast()
            }

            is OnCommandDownClicked -> orbit.intent {
                val moveResult = mainRepository.moveCommandDown(event.id)
                if (moveResult.isFailure) showFailureToast()
            }

            is OnCommandUpClicked -> orbit.intent {
                val moveResult = mainRepository.moveCommandUp(event.id)
                if (moveResult.isFailure) showFailureToast()
            }

            is OnDeleteCommandClicked -> orbit.intent {
                val command = state.ui.commands.find { it.id == event.id } ?: return@intent
                val title = stringProvider.getString(Res.string.commands_delete_title)
                val subtitle = stringProvider.getString(
                    Res.string.commands_delete_subtitle,
                    command.command.take(15)
                )
                val confirmButton = stringProvider.getString(Res.string.delete)
                val dismissButton = stringProvider.getString(Res.string.cancel)
                reduce {
                    state.copy(
                        commandForDeletionId = command.id,
                        ui = state.ui.copy(
                            deleteCommandDialogState = DeleteCommandDialogState(
                                isVisible = true,
                                title = title,
                                subtitle = subtitle,
                                confirmButton = confirmButton,
                                dismissButton = dismissButton,
                            )
                        )
                    )
                }
            }

            OnDeleteCommandDialogConfirm -> orbit.intent {
                val deleteResult = mainRepository.deleteCommand(state.commandForDeletionId)
                reduce {
                    state.copy(
                        commandForDeletionId = -1L,
                        ui = state.ui.copy(
                            deleteCommandDialogState = state.ui.deleteCommandDialogState.copy(
                                isVisible = false
                            )
                        )
                    )
                }
                if (deleteResult.isFailure) showFailureToast()
            }

            OnDeleteCommandDialogDismiss -> orbit.intent {
                reduce {
                    state.copy(
                        commandForDeletionId = -1L,
                        ui = state.ui.copy(
                            deleteCommandDialogState = state.ui.deleteCommandDialogState.copy(
                                isVisible = false
                            )
                        )
                    )
                }
            }

            is OnTabLeftClicked -> orbit.intent {
                val moveResult = mainRepository.moveTabLeft(event.id)
                if (moveResult.isFailure) showFailureToast()
            }

            is OnTabRightClicked -> orbit.intent {
                val moveResult = mainRepository.moveTabRight(event.id)
                if (moveResult.isFailure) showFailureToast()
            }

            is OnTabEditClicked -> orbit.intent {
                val tab = state.initialTabs.find { it.tab.id == event.id } ?: return@intent
                val title = stringProvider.getString(Res.string.tab_edit_title)
                val confirmButton = stringProvider.getString(Res.string.edit)
                val dismissButton = stringProvider.getString(Res.string.cancel)
                reduce {
                    state.copy(
                        tabForEditId = tab.tab.id,
                        ui = state.ui.copy(
                            editTabDialogState = EditTabDialogState(
                                isVisible = true,
                                title = title,
                                initialName = tab.tab.name,
                                confirmButton = confirmButton,
                                dismissButton = dismissButton
                            )
                        )
                    )
                }
            }

            is OnTabEditDialogTextChanged -> orbit.intent {
                reduce {
                    state.copy(
                        ui = state.ui.copy(
                            editTabDialogState = state.ui.editTabDialogState.copy(
                                initialName = event.text
                            )
                        )
                    )
                }
            }

            OnTabEditDialogConfirm -> orbit.intent {
                val renameResult = mainRepository.renameTab(
                    state.tabForEditId,
                    state.ui.editTabDialogState.initialName
                )
                reduce {
                    state.copy(
                        tabForEditId = -1L,
                        ui = state.ui.copy(
                            editTabDialogState = state.ui.editTabDialogState.copy(
                                isVisible = false
                            )
                        )
                    )
                }
                if (renameResult.isFailure) showFailureToast()
            }

            OnTabEditDialogDismiss -> orbit.intent {
                reduce {
                    state.copy(
                        tabForEditId = -1L,
                        ui = state.ui.copy(
                            editTabDialogState = state.ui.editTabDialogState.copy(
                                isVisible = false
                            )
                        )
                    )
                }
            }

            is OnDeleteTabClicked -> orbit.intent {
                val tab = state.initialTabs.find { it.tab.id == event.id } ?: return@intent
                val title = stringProvider.getString(Res.string.tab_delete_title)
                val subtitle = stringProvider.getString(
                    Res.string.tab_delete_subtitle,
                    tab.tab.name
                )
                val confirmButton = stringProvider.getString(Res.string.delete)
                val dismissButton = stringProvider.getString(Res.string.cancel)
                reduce {
                    state.copy(
                        tabForDeletionId = tab.tab.id,
                        ui = state.ui.copy(
                            deleteTabDialogState = HomeViewState.DeleteTabDialogState(
                                isVisible = true,
                                title = title,
                                subtitle = subtitle,
                                confirmButton = confirmButton,
                                dismissButton = dismissButton,
                            )
                        )
                    )
                }
            }

            OnDeleteTabDialogDismiss -> orbit.intent {
                reduce {
                    state.copy(
                        tabForDeletionId = -1L,
                        ui = state.ui.copy(
                            deleteTabDialogState = state.ui.deleteTabDialogState.copy(
                                isVisible = false
                            )
                        )
                    )
                }
            }

            OnDeleteTabDialogConfirm -> orbit.intent {
                val deleteResult = mainRepository.deleteTab(state.tabForDeletionId)
                reduce {
                    state.copy(
                        tabForDeletionId = -1L,
                        ui = state.ui.copy(
                            deleteTabDialogState = state.ui.deleteTabDialogState.copy(
                                isVisible = false
                            )
                        )
                    )
                }
                if (deleteResult.isFailure) showFailureToast()
            }

            is OnCopyCommandClicked -> orbit.intent {
                val command = state.ui.commands.find { it.id == event.id } ?: return@intent
                customClipboardManager.copy(command.command)
                mainToastEvents.emit(
                    state = ToastState.Data(
                        type = ToastState.Type.SUCCESS,
                        message = stringProvider.getString(Res.string.command_copy)
                    )
                )
            }
        }
    }

    init {
        viewModelScope.launch {
            orbit.container.stateFlow.collect { }
        }

        viewModelScope.launch(AppMainDispatcher) {
            mainRepository.subscribeToTabs()
                .catch { showFailureToast() }
                .collect { tabsWithCommands ->
                    orbit.intent {
                        val tabHint = stringProvider.getString(Res.string.add_tab_name_hint)
                        val commandHint = stringProvider.getString(Res.string.add_command_hint)
                        val descriptionHint = stringProvider.getString(Res.string.add_description_hint)
                        reduce {
                            val selectedTabId = when {
                                tabsWithCommands.isEmpty() -> -1L
                                state.ui.selectedTabId != -1L -> state.ui.selectedTabId
                                else -> tabsWithCommands.first().tab.id
                            }
                            val selectedTabName = when {
                                selectedTabId == -1L -> ""
                                else -> tabsWithCommands.find { it.tab.id == selectedTabId }?.tab?.name
                                    ?: ""
                            }
                            state.copy(
                                initialTabs = tabsWithCommands,
                                ui = state.ui.copy(
                                    selectedTabId = selectedTabId,
                                    tabs = tabsWithCommands.map {
                                        HomeViewState.HomeTab(it.tab.id, it.tab.name)
                                    },
                                    addBannerViewState = AddBannerViewState(
                                        isExpanded = state.ui.addBannerViewState.isExpanded,
                                        hasTabs = tabsWithCommands.isNotEmpty(),
                                        selectedTabName = selectedTabName,
                                        tabInputViewState = InputViewState(
                                            query = "",
                                            hint = tabHint,
                                            maxLines = 1,
                                            singleLine = true,
                                            maxLength = MAX_LENGTH_TAB_NAME,
                                            icon = InputViewState.InputIcon.TAB
                                        ),
                                        commandInputViewState = InputViewState(
                                            query = "",
                                            hint = commandHint,
                                            maxLines = 1,
                                            singleLine = true,
                                            maxLength = MAX_LENGTH_COMMANDS_FIELDS,
                                            icon = InputViewState.InputIcon.COMMAND
                                        ),
                                        descriptionInputViewState = InputViewState(
                                            query = "",
                                            hint = descriptionHint,
                                            maxLines = 3,
                                            singleLine = false,
                                            maxLength = MAX_LENGTH_COMMANDS_FIELDS,
                                            icon = InputViewState.InputIcon.DESCRIPTION
                                        )
                                    ),
                                    commands = tabsWithCommands.find { it.tab.id == selectedTabId }?.commands?.map {
                                        CommandState(
                                            id = it.id,
                                            isEditMode = false,
                                            command = it.text,
                                            description = it.description
                                        )
                                    } ?: emptyList()
                                )
                            )
                        }
                    }
                }
        }
    }

    private suspend fun showFailureToast() {
        mainToastEvents.emit(
            state = ToastState.Data(
                type = ToastState.Type.ERROR,
                message = stringProvider.getString(Res.string.common_error)
            )
        )
    }

    @AssistedFactory
    @ViewModelAssistedFactoryKey(HomeViewModel::class)
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ViewModelAssistedFactory {
        override fun create(extras: CreationExtras): HomeViewModel =
            create(createViewModelSavedStateHandle(extras))

        fun create(@Assisted savedStateHandle: SavedStateHandle): HomeViewModel
    }

    @Serializable
    private data class HomeState(
        val initialTabs: List<TabWithCommandsModel> = emptyList(),
        val commandForDeletionId: Long = -1L,
        val tabForDeletionId: Long = -1L,
        val tabForEditId: Long = -1L,
        val ui: HomeViewState = HomeViewState(),
    )

    private companion object {

        const val MAX_LENGTH_COMMANDS_FIELDS = 2000
        const val MAX_LENGTH_TAB_NAME = 50
    }
}
