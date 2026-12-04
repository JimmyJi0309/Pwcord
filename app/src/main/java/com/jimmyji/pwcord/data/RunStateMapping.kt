package com.jimmyji.pwcord.data

import com.jimmyji.pwcord.data.ssh.RunResult

/** 结果到落库状态的映射。HostKeyUnknown 需要用户确认，不写入 lastRunState。 */
fun RunResult.toRunState(): RunState? = when (this) {
    is RunResult.Success -> RunState.SUCCESS
    is RunResult.ExitNonZero -> RunState.EXIT_NON_ZERO
    RunResult.Timeout -> RunState.TIMEOUT
    is RunResult.AuthFailed -> RunState.AUTH_FAILED
    is RunResult.HostKeyMismatch -> RunState.HOST_KEY_MISMATCH
    is RunResult.NetworkError -> RunState.NETWORK_ERROR
    is RunResult.HostKeyUnknown -> null
}
