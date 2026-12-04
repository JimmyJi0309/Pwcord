package com.jimmyji.pwcord.data.ssh

/** 一次执行的最终结果。UI 与通知只根据它渲染，不再做二次判断。 */
sealed interface RunResult {
    data class Success(val stdout: String, val stderr: String, val exitCode: Int) : RunResult
    data class ExitNonZero(val stdout: String, val stderr: String, val exitCode: Int) : RunResult
    data class AuthFailed(val detail: String) : RunResult
    data class HostKeyUnknown(
        val hostPort: String,
        val keyType: String,
        val fingerprint: String,
    ) : RunResult

    data class HostKeyMismatch(val expected: String, val actual: String) : RunResult
    data object Timeout : RunResult
    data class NetworkError(val detail: String) : RunResult
}
