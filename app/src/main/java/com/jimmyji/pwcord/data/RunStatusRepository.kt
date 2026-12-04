package com.jimmyji.pwcord.data

import com.jimmyji.pwcord.data.ssh.RunResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 一次执行产生、等待 UI 消费的结果（结果页/弹窗）。runId 区分同一片段的多次执行。 */
data class RunOutcome(
    val snippetId: Long,
    val runId: Long,
    val result: RunResult,
)

/**
 * 进程内运行状态，由 [com.jimmyji.pwcord.AppContainer] 持有单例。
 *
 * - [statuses]：上次终态（规格要求的 Map<Long, RunState>）；
 * - [runningIds]：正在执行的片段（Running 不在 RunState 枚举内，单列避免污染 DB 枚举）；
 * - [outcomes]：等待 UI 一次性消费的详细结果（指纹弹窗、stdout/stderr 结果页需要）。
 *
 * 服务写入，界面 collectAsStateWithLifecycle 订阅；不广播、不轮询数据库。
 */
class RunStatusRepository {

    private val _statuses = MutableStateFlow<Map<Long, RunState>>(emptyMap())
    val statuses: StateFlow<Map<Long, RunState>> = _statuses.asStateFlow()

    private val _runningIds = MutableStateFlow<Set<Long>>(emptySet())
    val runningIds: StateFlow<Set<Long>> = _runningIds.asStateFlow()

    private val _outcomes = MutableStateFlow<Map<Long, RunOutcome>>(emptyMap())
    val outcomes: StateFlow<Map<Long, RunOutcome>> = _outcomes.asStateFlow()

    private var nextRunId = 0L

    fun start(snippetId: Long) {
        _runningIds.update { it + snippetId }
    }

    fun finish(snippetId: Long, state: RunState?, result: RunResult) {
        _runningIds.update { it - snippetId }
        if (state != null) {
            _statuses.update { it + (snippetId to state) }
        }
        val outcome = RunOutcome(snippetId, ++nextRunId, result)
        _outcomes.update { it + (snippetId to outcome) }
    }

    fun consumeOutcome(snippetId: Long) {
        _outcomes.update { it - snippetId }
    }

    fun clearAll() {
        _statuses.value = emptyMap()
        _runningIds.value = emptySet()
        _outcomes.value = emptyMap()
    }
}
