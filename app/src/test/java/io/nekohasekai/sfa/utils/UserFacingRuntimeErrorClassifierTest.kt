package io.nekohasekai.sfa.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserFacingRuntimeErrorClassifierTest {
    @Test
    fun `classifies command sock failure as local engine unavailable`() {
        val error = IllegalStateException(
            "rpc error: code = DeadlineExceeded desc = latest balancer error: transport: Error while dialing: dial unix /data/user/0/app.simplebox.vpn/files/command.sock: connect: no such file or directory",
        )

        val kind = UserFacingRuntimeErrorClassifier.classify(
            throwable = error,
            startedByUser = true,
            commandSocketReady = false,
        )

        assertEquals(RuntimeFailureKind.LocalEngineUnavailable, kind)
        assertTrue(
            UserFacingRuntimeErrorClassifier.isTransientCommandFailure(
                throwable = error,
                startedByUser = true,
                commandSocketReady = false,
            ),
        )
    }

    @Test
    fun `classifies invalid session as access session expired`() {
        val kind = UserFacingRuntimeErrorClassifier.classify(
            throwable = IllegalStateException("Invalid session"),
            startedByUser = false,
            commandSocketReady = true,
        )

        assertEquals(RuntimeFailureKind.AccessSessionExpired, kind)
    }

    @Test
    fun `classifies stop vpn before billing hint`() {
        val kind = UserFacingRuntimeErrorClassifier.classify(
            throwable = IllegalStateException("Stop VPN before loading plans"),
            startedByUser = false,
            commandSocketReady = true,
        )

        assertEquals(RuntimeFailureKind.StopVpnBeforeBilling, kind)
    }
}
