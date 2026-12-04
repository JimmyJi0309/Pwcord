package com.jimmyji.pwcord.data

import com.jimmyji.pwcord.data.ssh.RunResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunStateMappingTest {

    @Test
    fun successMapsToSuccessState() {
        assertEquals(
            RunState.SUCCESS,
            RunResult.Success("out", "", 0).toRunState(),
        )
    }

    @Test
    fun nonZeroExitMapsToExitNonZero() {
        assertEquals(
            RunState.EXIT_NON_ZERO,
            RunResult.ExitNonZero("out", "err", 3).toRunState(),
        )
    }

    @Test
    fun timeoutMapsToTimeout() {
        assertEquals(RunState.TIMEOUT, RunResult.Timeout.toRunState())
    }

    @Test
    fun authFailureMapsToAuthFailed() {
        assertEquals(
            RunState.AUTH_FAILED,
            RunResult.AuthFailed("detail").toRunState(),
        )
    }

    @Test
    fun hostKeyMismatchMapsToMismatch() {
        assertEquals(
            RunState.HOST_KEY_MISMATCH,
            RunResult.HostKeyMismatch("SHA256:a", "SHA256:b").toRunState(),
        )
    }

    @Test
    fun networkErrorMapsToNetworkError() {
        assertEquals(
            RunState.NETWORK_ERROR,
            RunResult.NetworkError("detail").toRunState(),
        )
    }

    @Test
    fun unknownHostKeyIsNotPersisted() {
        assertNull(
            RunResult.HostKeyUnknown("host:22", "ssh-ed25519", "SHA256:x").toRunState(),
        )
    }
}
