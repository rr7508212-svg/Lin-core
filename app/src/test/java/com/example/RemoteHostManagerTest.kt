package com.example

import com.example.core.remote.RemoteHostManager
import com.example.core.remote.RemoteHostProfile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemoteHostManagerTest {
    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun buildsSshSftpAndTunnelCommandsCorrectly() {
        val profile = RemoteHostProfile(
            name = "Prod VPS",
            host = "203.0.113.10",
            port = 2222,
            username = "ubuntu",
            keyPathHint = "~/.ssh/id_ed25519",
            localForward = "8080:127.0.0.1:8080",
        )
        assertEquals(
            """ssh -p 2222 -i "~/.ssh/id_ed25519" -L 8080:127.0.0.1:8080 ubuntu@203.0.113.10""",
            profile.buildSshCommand(),
        )
        assertEquals(
            """sftp -P 2222 -i "~/.ssh/id_ed25519" ubuntu@203.0.113.10""",
            profile.buildSftpCommand(),
        )
        assertTrue(profile.buildTunnelCommand(3000, 80).contains("-N -L 3000:127.0.0.1:80"))
    }

    @Test
    fun persistsAndReloadsHostsWithoutPasswords() = runBlocking {
        val mgr = RemoteHostManager(tempDir.root)
        val original = listOf(
            RemoteHostProfile(
                id = "h1",
                name = "Home PC",
                host = "192.168.1.42",
                port = 22,
                username = "dev",
                tag = "Home PC",
                lastLatencyMs = 14L,
                lastOnline = true,
            ),
        )
        mgr.saveHosts(original)
        val loaded = mgr.loadHosts()
        assertEquals(1, loaded.size)
        assertEquals("Home PC", loaded[0].name)
        assertEquals("192.168.1.42", loaded[0].host)
        assertEquals(14L, loaded[0].lastLatencyMs)
        assertEquals(true, loaded[0].lastOnline)
    }
}
