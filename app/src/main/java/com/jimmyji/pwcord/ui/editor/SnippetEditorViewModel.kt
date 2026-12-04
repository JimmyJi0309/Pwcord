package com.jimmyji.pwcord.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jimmyji.pwcord.R
import com.jimmyji.pwcord.data.AuthType
import com.jimmyji.pwcord.data.Snippet
import com.jimmyji.pwcord.data.SnippetInput
import com.jimmyji.pwcord.data.SnippetRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 编辑页状态。编辑模式从不解密回填明文，只用 hasStored* 标记「已保存」。
 */
data class EditorUiState(
    val loading: Boolean = true,
    val isEditing: Boolean = false,
    val name: String = "",
    val command: String = "",
    val host: String = "",
    val port: String = "22",
    val username: String = "",
    val authType: AuthType = AuthType.PASSWORD,
    val password: String = "",
    val passphrase: String = "",
    val keyFileName: String? = null,
    val keySelected: Boolean = false,
    val hasStoredPassword: Boolean = false,
    val hasStoredKey: Boolean = false,
    val hasStoredPassphrase: Boolean = false,
    val timeoutSeconds: String = "30",
    val saving: Boolean = false,
    val saved: Boolean = false,
    val errorMessageRes: Int? = null,
    val dirty: Boolean = false,
) {
    val portValid: Boolean get() = port.toIntOrNull()?.let { it in 1..65535 } == true

    val timeoutValid: Boolean get() = timeoutSeconds.toIntOrNull()?.let { it in 1..600 } == true

    val requiredFilled: Boolean
        get() = name.isNotBlank() && command.isNotBlank() && host.isNotBlank() && username.isNotBlank()

    val credentialsReady: Boolean
        get() = when (authType) {
            AuthType.PASSWORD -> password.isNotEmpty() || hasStoredPassword
            AuthType.PRIVATE_KEY -> keySelected || hasStoredKey
        }

    val canSave: Boolean
        get() = requiredFilled && portValid && timeoutValid && credentialsReady && !saving && !saved
}

private data class EditorSnapshot(
    val name: String,
    val command: String,
    val host: String,
    val port: String,
    val username: String,
    val authType: AuthType,
    val password: String,
    val passphrase: String,
    val keySelected: Boolean,
    val timeoutSeconds: String,
)

private fun EditorUiState.snapshot(): EditorSnapshot = EditorSnapshot(
    name = name,
    command = command,
    host = host,
    port = port,
    username = username,
    authType = authType,
    password = password,
    passphrase = passphrase,
    keySelected = keySelected,
    timeoutSeconds = timeoutSeconds,
)

class SnippetEditorViewModel(
    private val repository: SnippetRepository,
    private val snippetId: Long?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState(isEditing = snippetId != null))
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var privateKeyBytes: ByteArray? = null
    private var existing: Snippet? = null
    private var initialSnapshot: EditorSnapshot? = null

    init {
        if (snippetId == null) {
            _uiState.update { it.copy(loading = false) }
            initialSnapshot = _uiState.value.snapshot()
        } else {
            viewModelScope.launch {
                val snippet = repository.getById(snippetId)
                if (snippet == null) {
                    _uiState.update {
                        it.copy(loading = false, errorMessageRes = R.string.editor_error_save)
                    }
                    initialSnapshot = _uiState.value.snapshot()
                    return@launch
                }
                existing = snippet
                _uiState.value = EditorUiState(
                    loading = false,
                    isEditing = true,
                    name = snippet.name,
                    command = snippet.command,
                    host = snippet.host,
                    port = snippet.port.toString(),
                    username = snippet.username,
                    authType = snippet.authType,
                    hasStoredPassword = snippet.passwordEnc != null,
                    hasStoredKey = snippet.keyEnc != null,
                    hasStoredPassphrase = snippet.passphraseEnc != null,
                    timeoutSeconds = (snippet.timeoutMs / 1000).toString(),
                )
                initialSnapshot = _uiState.value.snapshot()
            }
        }
    }

    fun onNameChange(value: String) = update { it.copy(name = value) }

    fun onCommandChange(value: String) = update { it.copy(command = value) }

    fun onHostChange(value: String) = update { it.copy(host = value) }

    fun onPortChange(value: String) = update {
        it.copy(port = value.filter(Char::isDigit).take(5))
    }

    fun onUsernameChange(value: String) = update { it.copy(username = value) }

    fun onAuthTypeChange(value: AuthType) = update { it.copy(authType = value) }

    fun onPasswordChange(value: String) = update { it.copy(password = value) }

    fun onPassphraseChange(value: String) = update { it.copy(passphrase = value) }

    fun onTimeoutChange(value: String) = update {
        it.copy(timeoutSeconds = value.filter(Char::isDigit).take(3))
    }

    fun onKeySelected(fileName: String, bytes: ByteArray) {
        privateKeyBytes?.fill(0)
        privateKeyBytes = bytes
        update { it.copy(keyFileName = fileName, keySelected = true, errorMessageRes = null) }
    }

    fun onKeyReadFailed() = update { it.copy(errorMessageRes = R.string.editor_error_key_read) }

    fun clearError() = update { it.copy(errorMessageRes = null) }

    fun save() {
        val state = _uiState.value
        if (state.saving || state.saved) return
        if (!state.canSave) {
            reportValidation(state)
            return
        }
        val port = state.port.toInt()
        val timeoutSeconds = state.timeoutSeconds.toInt()
        _uiState.update { it.copy(saving = true, errorMessageRes = null) }

        viewModelScope.launch {
            try {
                repository.save(
                    input = SnippetInput(
                        name = state.name,
                        command = state.command,
                        host = state.host,
                        port = port,
                        username = state.username,
                        authType = state.authType,
                        password = state.password.ifEmpty { null },
                        privateKeyBytes = privateKeyBytes,
                        passphrase = state.passphrase.ifEmpty { null },
                        timeoutSeconds = timeoutSeconds,
                    ),
                    existing = existing,
                )
                privateKeyBytes?.fill(0)
                privateKeyBytes = null
                _uiState.update { it.copy(saving = false, saved = true, dirty = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(saving = false, errorMessageRes = R.string.editor_error_save)
                }
            }
        }
    }

    private fun update(block: (EditorUiState) -> EditorUiState) {
        _uiState.update { current ->
            val next = block(current)
            next.copy(dirty = initialSnapshot != null && next.snapshot() != initialSnapshot)
        }
    }

    private fun reportValidation(state: EditorUiState) {
        val message = when {
            !state.portValid -> R.string.editor_error_port
            !state.timeoutValid -> R.string.editor_error_timeout
            !state.credentialsReady && state.authType == AuthType.PASSWORD ->
                R.string.editor_error_password

            !state.credentialsReady -> R.string.editor_error_key
            else -> null
        } ?: return
        _uiState.update { it.copy(errorMessageRes = message) }
    }

    companion object {
        fun factory(repository: SnippetRepository, snippetId: Long?): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { SnippetEditorViewModel(repository, snippetId) }
            }
    }
}
