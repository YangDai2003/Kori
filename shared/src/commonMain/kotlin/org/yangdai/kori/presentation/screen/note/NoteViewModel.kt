package org.yangdai.kori.presentation.screen.note

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.text.substring
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import knet.ConnectivityObserver
import knet.ai.AI
import knet.ai.GenerationResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.yangdai.kori.data.local.dao.FolderDao
import org.yangdai.kori.data.local.entity.NoteEntity
import org.yangdai.kori.data.local.entity.NoteType
import org.yangdai.kori.data.local.entity.SnapshotEntity
import org.yangdai.kori.domain.repository.DataStoreRepository
import org.yangdai.kori.domain.repository.FolderRepository
import org.yangdai.kori.domain.repository.NoteRepository
import org.yangdai.kori.domain.repository.SnapshotRepository
import org.yangdai.kori.domain.sort.FolderSortType
import org.yangdai.kori.presentation.component.note.AIAssistEvent
import org.yangdai.kori.presentation.navigation.Screen
import org.yangdai.kori.presentation.navigation.UiEvent
import org.yangdai.kori.presentation.screen.settings.EditorPaneState
import org.yangdai.kori.presentation.screen.settings.TemplatePaneState
import org.yangdai.kori.presentation.util.Constants
import org.yangdai.kori.presentation.util.Constants.LLMConfig.getLLMConfig
import kotlin.time.Clock
import kotlin.uuid.Uuid


class NoteViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val folderRepository: FolderRepository,
    private val noteRepository: NoteRepository,
    private val snapshotRepository: SnapshotRepository,
    private val dataStoreRepository: DataStoreRepository,
    connectivityObserver: ConnectivityObserver,
    private val route: Screen.Note,
) : ViewModel() {

    // 笔记状态
    val titleState = TextFieldState()
    val contentState = TextFieldState()

    /**
     * Whether an existing note should be opened directly in reading mode.
     * New notes (empty route id, including restored unsaved notes) always open in edit mode.
     */
    val initialReadView: Boolean = route.id.isNotEmpty() &&
            dataStoreRepository.getBoolean(Constants.Preferences.IS_DEFAULT_READING_VIEW)

    private val _uiEventChannel = Channel<UiEvent>()
    val uiEventFlow = _uiEventChannel.receiveAsFlow()

    private val _noteEditingState = MutableStateFlow(NoteEditingState())
    val editingState = _noteEditingState.asStateFlow()
    private var oNote = NoteEntity()

    init {
        viewModelScope.launch {
            val savedId = savedStateHandle.get<String>("newId") ?: ""
            if (route.id.isEmpty() && savedId.isEmpty()) {
                titleState.setTextAndPlaceCursorAtEnd(route.sharedContentTitle)
                contentState.setTextAndPlaceCursorAtEnd(route.sharedContentText)
                val currentTime = Clock.System.now().toString()
                val newId = Uuid.random().toString()
                savedStateHandle["newId"] = newId
                _noteEditingState.update {
                    it.copy(
                        id = newId,
                        folderId = route.folderId,
                        createdAt = currentTime,
                        updatedAt = currentTime,
                        noteType = NoteType.entries[route.noteType]
                    )
                }
                oNote = NoteEntity()
            } else {
                val id = route.id.ifEmpty { savedId }
                noteRepository.getNoteById(id)?.let { note ->
                    titleState.setTextAndPlaceCursorAtEnd(note.title)
                    contentState.setTextAndPlaceCursorAtEnd(note.content)
                    _noteEditingState.update {
                        it.copy(
                            id = note.id,
                            createdAt = note.createdAt,
                            updatedAt = note.updatedAt,
                            isPinned = note.isPinned,
                            isDeleted = note.isDeleted,
                            folderId = note.folderId,
                            noteType = note.noteType,
                            isTemplate = note.isTemplate
                        )
                    }
                    oNote = note
                }
            }
            titleState.undoState.clearHistory()
            contentState.undoState.clearHistory()
        }
    }

    val formatterState = combine(
        dataStoreRepository.stringFlow(Constants.Preferences.DATE_FORMATTER),
        dataStoreRepository.stringFlow(Constants.Preferences.TIME_FORMATTER)
    ) { dateFormatter, timeFormatter ->
        TemplatePaneState(
            dateFormatter = dateFormatter,
            timeFormatter = timeFormatter
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), TemplatePaneState())

    val templates = noteRepository.getAllTemplates().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val snapshots = _noteEditingState.flatMapLatest { noteEditingState ->
        snapshotRepository.getSnapshotsByNoteIdFlow(noteEditingState.id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val editorState = combine(
        dataStoreRepository.booleanFlow(Constants.Preferences.SHOW_LINE_NUMBER),
        dataStoreRepository.booleanFlow(Constants.Preferences.IS_LINTING_ENABLED),
        dataStoreRepository.booleanFlow(Constants.Preferences.IS_DEFAULT_READING_VIEW),
        dataStoreRepository.floatFlow(Constants.Preferences.EDITOR_WEIGHT, 0.5f),
        dataStoreRepository.booleanFlow(Constants.Preferences.SYNTAX_HIGHLIGHTING, true)
    ) { showLineNumber, isLintingEnabled, isDefaultReadingView, editorWeight, isSyntaxHighlightingEnabled ->
        EditorPaneState(
            isLineNumberVisible = showLineNumber,
            isLintingEnabled = isLintingEnabled,
            isDefaultReadingView = isDefaultReadingView,
            editorWeight = editorWeight,
            isSyntaxHighlightingEnabled = isSyntaxHighlightingEnabled
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        EditorPaneState()
    )

    fun changeDefaultEditorWeight(weight: Float) {
        viewModelScope.launch {
            dataStoreRepository.putFloat(Constants.Preferences.EDITOR_WEIGHT, weight)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val foldersWithNoteCounts: StateFlow<List<FolderDao.FolderWithNoteCount>> = dataStoreRepository
        .intFlow(Constants.Preferences.FOLDER_SORT_TYPE)
        .map { FolderSortType.fromValue(it) }
        .distinctUntilChanged()
        .flatMapLatest { sortType ->
            folderRepository.getFoldersWithNoteCounts(sortType)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = emptyList()
        )

    fun moveNoteToTrash() {
        viewModelScope.launch {
            _noteEditingState.update { it.copy(isDeleted = true) }
            if (oNote.id.isNotEmpty()) {
                noteRepository.updateNote(
                    NoteEntity(
                        id = _noteEditingState.value.id,
                        title = titleState.text.toString(),
                        content = contentState.text.toString(),
                        folderId = _noteEditingState.value.folderId,
                        createdAt = _noteEditingState.value.createdAt,
                        updatedAt = Clock.System.now().toString(),
                        isDeleted = true,
                        isTemplate = false,
                        isPinned = false,
                        noteType = _noteEditingState.value.noteType
                    )
                )
            }
            _uiEventChannel.send(UiEvent.NavigateUp)
        }
    }

    fun moveNoteToFolder(folderId: String?) {
        _noteEditingState.update {
            it.copy(folderId = folderId)
        }
    }

    fun toggleNotePin() {
        _noteEditingState.update {
            it.copy(isPinned = !it.isPinned)
        }
    }

    fun updateNoteType(noteType: NoteType) {
        _noteEditingState.update {
            it.copy(noteType = noteType)
        }
    }

    fun saveNoteAsTemplate() {
        viewModelScope.launch {
            val currentTime = Clock.System.now().toString()
            val noteEntity = NoteEntity(
                id = Uuid.random().toString(),
                title = titleState.text.toString()
                    .ifBlank { "Template_${Clock.System.now().toEpochMilliseconds()}" },
                content = contentState.text.toString(),
                folderId = null,
                createdAt = currentTime,
                updatedAt = currentTime,
                isDeleted = false,
                isTemplate = true,
                isPinned = false,
                noteType = _noteEditingState.value.noteType
            )
            noteRepository.insertNote(noteEntity)
        }
    }

    private val saveScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun saveOrUpdateNote() {
        if (_noteEditingState.value.isDeleted) return
        val newNote = NoteEntity(
            id = _noteEditingState.value.id,
            title = titleState.text.toString(),
            content = contentState.text.toString(),
            folderId = _noteEditingState.value.folderId,
            createdAt = _noteEditingState.value.createdAt,
            updatedAt = Clock.System.now().toString(),
            isPinned = _noteEditingState.value.isPinned,
            noteType = _noteEditingState.value.noteType
        )
        saveScope.launch {
            if (oNote.id.isEmpty()) {
                if (newNote.title.isNotBlank() || newNote.content.isNotBlank()) {
                    noteRepository.insertNote(newNote)
                    oNote = newNote
                }
            } else {
                if (oNote.title != newNote.title || oNote.content != newNote.content ||
                    oNote.folderId != newNote.folderId || oNote.noteType != newNote.noteType ||
                    oNote.isPinned != newNote.isPinned
                ) {
                    noteRepository.updateNote(newNote)
                    if (oNote.content != newNote.content)
                        snapshotRepository.saveNewSnapshotForNote(
                            noteId = oNote.id,
                            content = oNote.content
                        )
                    oNote = newNote
                }
            }
        }
    }

    fun deleteSnapshot(snapshot: SnapshotEntity) {
        viewModelScope.launch {
            snapshotRepository.deleteSnapshot(snapshot)
        }
    }

    fun clearSnapshots() {
        viewModelScope.launch {
            snapshotRepository.deleteSnapshotsByNoteId(_noteEditingState.value.id)
        }
    }

    /*----*/

    val showAI = combine(
        connectivityObserver.observe(),
        dataStoreRepository.booleanFlow(Constants.Preferences.IS_AI_ENABLED),
        _noteEditingState.map { it.noteType }.distinctUntilChanged()
    ) { status, isAiEnabled, noteType ->
        status == ConnectivityObserver.Status.Connected && isAiEnabled && noteType != NoteType.Drawing
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating = _isGenerating.asStateFlow()

    fun onAIAssistEvent(event: AIAssistEvent) {
        viewModelScope.launch {
            _isGenerating.update { true }
            val selection = contentState.selection
            val selectedText = contentState.text.substring(selection)
            val llmConfig = dataStoreRepository.getLLMConfig()
            val customInstructions = dataStoreRepository.getString(
                Constants.LLMConfig.CUSTOM_INSTRUCTIONS
            )
            val response = AI.executePrompt(
                lLMProvider = llmConfig.provider,
                baseUrl = llmConfig.baseUrl,
                model = llmConfig.model,
                apiKey = llmConfig.apiKey,
                userInput = when (event) {
                    AIAssistEvent.Rewrite -> AI.EventPrompt.REWRITE + "\n" + selectedText
                    AIAssistEvent.Summarize -> AI.EventPrompt.SUMMARIZE + "\n" + selectedText
                    AIAssistEvent.Elaborate -> AI.EventPrompt.ELABORATE + "\n" + selectedText
                    AIAssistEvent.Proofread -> AI.EventPrompt.PROOFREAD + "\n" + selectedText
                    AIAssistEvent.Shorten -> AI.EventPrompt.SHORTEN + "\n" + selectedText
                    is AIAssistEvent.Generate -> event.prompt
                },
                systemPrompt = buildString {
                    append(
                        when (_noteEditingState.value.noteType) {
                            NoteType.PLAIN_TEXT -> AI.SystemPrompt.PLAIN_TEXT
                            NoteType.MARKDOWN -> AI.SystemPrompt.MARKDOWN
                            NoteType.TODO -> AI.SystemPrompt.TODO_TXT
                            else -> ""
                        }
                    )
                    if (customInstructions.isNotBlank()) {
                        append("\n").append(customInstructions)
                    }
                }
            )
            if (response is GenerationResult.Success) {
                contentState.edit { replace(selection.min, selection.max, response.text) }
            }
            _isGenerating.update { false }
        }
    }
}