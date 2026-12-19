package com.example.ui.desktop

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector

enum class WindowSnapMode(val label: String) {
    LEFT_HALF("Snap Left"),
    RIGHT_HALF("Snap Right"),
    TOP_HALF("Snap Top"),
    BOTTOM_HALF("Snap Bottom"),
    CENTER_LARGE("Center Focus"),
}

enum class DesktopAppType(
    val id: String,
    val label: String,
    val shortLabel: String,
    val defaultWidthFraction: Float,
    val defaultHeightFraction: Float,
) {
    FILES("files", "Files", "Files", 0.92f, 0.70f),
    BROWSER("browser", "Firefox", "Firefox", 0.95f, 0.78f),
    TERMINAL("terminal", "Terminal", "Terminal", 0.94f, 0.68f),
    EDITOR("editor", "Code Editor", "Editor", 0.94f, 0.72f),
    MONITOR("monitor", "System Monitor", "Monitor", 0.90f, 0.70f),
    DISTROS("distros", "Distros & Root", "Distros", 0.94f, 0.76f),
    WIN_APPS("win_apps", "Windows Apps", "WinApps", 0.94f, 0.78f),
    REMOTE_SSH("remote_ssh", "Remote & SSH", "SSH", 0.92f, 0.76f),
    PRO_HUB("pro_hub", "Pro Studio", "Pro", 0.94f, 0.78f),
    VNC("vnc", "Local Display", "Display", 0.96f, 0.74f),
    UI_STUDIO("ui_studio", "UI Studio", "UI Studio", 0.95f, 0.78f),
    ROOT_GUIDE("root_guide", "Root Assistant", "Root Guide", 0.94f, 0.76f),
    SETTINGS("settings", "Settings", "Settings", 0.96f, 0.80f);

    fun icon(): ImageVector = when (this) {
        FILES -> Icons.Outlined.Folder
        BROWSER -> Icons.Outlined.Language
        TERMINAL -> Icons.Outlined.Terminal
        EDITOR -> Icons.Outlined.Code
        MONITOR -> Icons.Outlined.Memory
        DISTROS -> Icons.Outlined.Layers
        WIN_APPS -> Icons.Outlined.Window
        REMOTE_SSH -> Icons.Outlined.Dns
        PRO_HUB -> Icons.Outlined.WorkspacePremium
        VNC -> Icons.Outlined.DesktopWindows
        UI_STUDIO -> Icons.Outlined.Palette
        ROOT_GUIDE -> Icons.Outlined.Security
        SETTINGS -> Icons.Outlined.Settings
    }

    companion object {
        fun fromId(id: String): DesktopAppType =
            entries.firstOrNull { it.id == id } ?: TERMINAL
    }
}

data class DesktopWindow(
    val id: String,
    val appType: DesktopAppType,
    val title: String,
    val workspace: Int = 1,
    val xFraction: Float = 0.03f,
    val yFraction: Float = 0.03f,
    val widthFraction: Float = 0.94f,
    val heightFraction: Float = 0.70f,
    val zOrder: Int = 0,
    val isMinimized: Boolean = false,
    val isMaximized: Boolean = false,
    val payload: String = "",
)

data class BrowserTab(
    val id: String,
    val title: String,
    val url: String,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isLoading: Boolean = false,
)

data class BootStatusUi(
    val isBooting: Boolean = true,
    val logs: List<String> = emptyList(),
    val progressFraction: Float = 0f,
    val statusLabel: String = "Starting LinCore kernel interface…",
)
