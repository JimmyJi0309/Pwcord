package com.jimmyji.pwcord.ui.list

import android.app.Application
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jimmyji.pwcord.AppContainer
import com.jimmyji.pwcord.PwcordApp
import com.jimmyji.pwcord.data.KnownHostRepository
import com.jimmyji.pwcord.data.RunOutcome
import com.jimmyji.pwcord.data.RunState
import com.jimmyji.pwcord.data.RunStatusRepository
import com.jimmyji.pwcord.data.Snippet
import com.jimmyji.pwcord.data.SnippetRepository
import com.jimmyji.pwcord.service.RunCommandService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SnippetItem(
    val snippet: Snippet,
    val running: Boolean,
    val state: RunState?,
)

data class ListUiState(
    val items: List<SnippetItem> = emptyList(),
    val loaded: Boolean = false,
)

class ListViewModel(
    private val app: Application,
    private val snippetRepository: SnippetRepository,
    private val knownHostRepository: KnownHostRepository,
    private val runStatusRepository: RunStatusRepository,
) : ViewModel() {

    val uiState: StateFlow<ListUiState> = combine(
        snippetRepository.observeAll(),
        runStatusRepository.statuses,
        runStatusRepository.runningIds,
    ) { snippets: List<Snippet>, statuses: Map<Long, RunState>, running: Set<Long> ->
        ListUiState(
            items = snippets.map { snippet ->
                SnippetItem(
                    snippet = snippet,
                    running = snippet.id in running,
                    state = statuses[snippet.id] ?: snippet.lastRunState,
                )
            },
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListUiState())

    /** 同一时刻只呈现最早的一次未消费结果。 */
    val pendingOutcome: StateFlow<RunOutcome?> = runStatusRepository.outcomes
        .map { outcomes -> outcomes.values.minByOrNull { it.runId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun run(snippetId: Long) {
        // 同一条正在执行时忽略本次点击（§8.2）。
        if (snippetId in runStatusRepository.runningIds.value) return
        startService(snippetId)
    }

    fun delete(snippetId: Long) {
        viewModelScope.launch { snippetRepository.delete(snippetId) }
    }

    /** 用户核对指纹后信任并自动重试一次。 */
    fun trustHostKey(outcome: RunOutcome, hostPort: String, keyType: String, fingerprint: String) {
        viewModelScope.launch {
            knownHostRepository.trust(hostPort, keyType, fingerprint)
            runStatusRepository.consumeOutcome(outcome.snippetId)
            startService(outcome.snippetId)
        }
    }

    fun consumeOutcome(outcome: RunOutcome) {
        runStatusRepository.consumeOutcome(outcome.snippetId)
    }

    private fun startService(snippetId: Long) {
        ContextCompat.startForegroundService(app, RunCommandService.intent(app, snippetId))
    }

    companion object {
        fun factory(container: AppContainer, app: PwcordApp): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    ListViewModel(
                        app = app,
                        snippetRepository = container.snippetRepository,
                        knownHostRepository = container.knownHostRepository,
                        runStatusRepository = container.runStatusRepository,
                    )
                }
            }
    }
}
