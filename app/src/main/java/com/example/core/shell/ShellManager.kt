package com.example.core.shell

import android.content.Context
import com.example.core.kernel.KernelSnapshot
import com.example.core.kernel.KernelTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class ShellManager(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val homeDir: File = File(context.filesDir, "home").also { it.mkdirs() }
    private val tabCounter = AtomicInteger(1)

    private val _sessions = MutableStateFlow<List<TerminalSession>>(emptyList())
    val sessions: StateFlow<List<TerminalSession>> = _sessions.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    @Volatile
    private var defaultUsername: String = "android"
    @Volatile
    private var defaultHostname: String = "lincore"

    fun updateIdentity(username: String, hostname: String) {
        defaultUsername = username.trim().ifBlank { "android" }
        defaultHostname = hostname.trim().ifBlank { "lincore" }
        _sessions.value.forEach { it.updateIdentity(defaultUsername, defaultHostname) }
    }

    fun ensureDefaultSession(snapshot: KernelSnapshot) {
        if (_sessions.value.isEmpty()) {
            createHostSession(snapshot)
        }
    }

    fun createHostSession(snapshot: KernelSnapshot, title: String? = null): TerminalSession {
        val number = tabCounter.getAndIncrement()
        val session = TerminalSession(
            initialTitle = title ?: "sh $number",
            mode = ShellMode.HOST_SHELL,
            homeDir = homeDir,
            cacheDir = context.cacheDir,
            shellPath = snapshot.shellPath,
            scope = scope,
            initialSnapshot = snapshot,
        ).also { it.updateIdentity(defaultUsername, defaultHostname) }
        addAndActivate(session)
        return session
    }

    fun createRootfsSession(
        snapshot: KernelSnapshot,
        distroName: String,
        rootfsDir: File,
        mode: ShellMode,
        customProotPath: String = "",
    ): TerminalSession {
        val number = tabCounter.getAndIncrement()
        val resolvedProot = if (mode == ShellMode.PROOT) {
            KernelTelemetry.findProotBinary(context, customProotPath)
        } else {
            null
        }
        val session = TerminalSession(
            initialTitle = "${distroName.lowercase().take(8)}#$number",
            mode = mode,
            homeDir = homeDir,
            cacheDir = context.cacheDir,
            shellPath = snapshot.shellPath,
            distroName = distroName,
            rootfsPath = rootfsDir.absolutePath,
            suPath = snapshot.suPath,
            prootPath = resolvedProot,
            scope = scope,
            initialSnapshot = snapshot,
        )
        addAndActivate(session)
        return session
    }

    fun selectSession(sessionId: String) {
        if (_sessions.value.any { it.id == sessionId }) {
            _activeSessionId.value = sessionId
        }
    }

    fun closeSession(sessionId: String, snapshot: KernelSnapshot) {
        val current = _sessions.value
        val target = current.firstOrNull { it.id == sessionId } ?: return
        target.close()
        val remaining = current.filterNot { it.id == sessionId }
        _sessions.value = remaining
        if (remaining.isEmpty()) {
            createHostSession(snapshot)
        } else if (_activeSessionId.value == sessionId) {
            _activeSessionId.value = remaining.last().id
        }
    }

    fun activeSession(): TerminalSession? {
        val id = _activeSessionId.value
        return _sessions.value.firstOrNull { it.id == id } ?: _sessions.value.firstOrNull()
    }

    fun shutdownAll() {
        _sessions.value.forEach { it.close() }
        _sessions.value = emptyList()
        _activeSessionId.value = null
    }

    private fun addAndActivate(session: TerminalSession) {
        _sessions.value = _sessions.value + session
        _activeSessionId.value = session.id
        session.start(showBanner = true)
    }
}
