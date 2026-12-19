package com.example.ui.desktop

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.ui.graphics.vector.ImageVector

enum class LinuxSettingsCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: List<String>,
) {
    ACCOUNT(
        "account",
        "Account & Linux OS",
        "Local user account, hostname & distro rootfs",
        listOf("account", "user", "username", "login", "profile", "hostname", "os", "linux", "distro", "rootfs", "iso", "ubuntu", "alpine", "setup"),
    ),
    NETWORK(
        "network",
        "Network Status",
        "Live Wi-Fi & cellular status, IP & DNS",
        listOf("wifi", "wi-fi", "network", "internet", "cellular", "ip", "dns", "ethernet", "vpn", "status", "connection"),
    ),
    BLUETOOTH(
        "bluetooth",
        "Bluetooth",
        "Adapter status & paired devices",
        listOf("bluetooth", "bt", "headphones", "speaker", "mouse", "keyboard", "pair", "wireless"),
    ),
    APPEARANCE(
        "appearance",
        "Appearance",
        "Theme, colors, wallpaper, dock & panel",
        listOf("theme", "dark", "light", "material", "wallpaper", "color", "dock", "panel", "icons", "preset", "style"),
    ),
    DISPLAYS(
        "displays",
        "Displays",
        "Resolution, fullscreen status bar & scaling",
        listOf("display", "screen", "resolution", "refresh", "status bar", "fullscreen", "brightness", "scale", "dpi"),
    ),
    SOUND(
        "sound",
        "Sound",
        "Media, ring & alarm output levels",
        listOf("sound", "audio", "volume", "speaker", "mute", "ring", "alarm", "media", "mic", "microphone"),
    ),
    NOTIFICATIONS(
        "notifications",
        "Notifications",
        "System banners, downloads & app alerts",
        listOf("notification", "alerts", "banner", "dnd", "do not disturb", "badge"),
    ),
    POWER(
        "power",
        "Power & Thermal",
        "Battery, CPU/GPU mode & cooling guard",
        listOf("power", "battery", "cpu", "gpu", "perf", "performance", "eco", "balanced", "thermal", "heat", "cool", "sleep"),
    ),
    KEYBOARD(
        "keyboard",
        "Keyboard & Shortcuts",
        "PC keyboard, extra keys & hotkeys",
        listOf("keyboard", "shortcuts", "hotkey", "ctrl", "alt", "tab", "super", "typing", "input", "ime"),
    ),
    TERMINAL(
        "terminal",
        "Terminal & Shell",
        "Font size, palettes, PRoot & history",
        listOf("terminal", "shell", "bash", "sh", "font", "palette", "proot", "history", "scroll", "cli"),
    ),
    STORAGE(
        "storage",
        "Storage",
        "Disk usage, Downloads & temp cache",
        listOf("storage", "disk", "space", "memory", "cache", "downloads", "files", "cleanup", "free"),
    ),
    APPS(
        "apps",
        "Apps & Defaults",
        "Firefox default browser & installed distros",
        listOf("apps", "applications", "default", "browser", "firefox", "distros", "packages", "uninstall"),
    ),
    PRIVACY(
        "privacy",
        "Privacy, Security & Root",
        "SELinux, root (su) & developer options",
        listOf("privacy", "security", "root", "su", "magisk", "selinux", "permissions", "developer", "adb"),
    ),
    DATETIME(
        "datetime",
        "Date, Time & Region",
        "Clock, timezone & system locale",
        listOf("date", "time", "clock", "timezone", "language", "locale", "region", "24h"),
    ),
    ACCESSIBILITY(
        "accessibility",
        "Accessibility",
        "Text scaling, contrast & touch targets",
        listOf("accessibility", "a11y", "text", "zoom", "contrast", "talkback", "captions", "touch"),
    ),
    ABOUT(
        "about",
        "About System",
        "Kernel, hardware, RAM & diagnostics",
        listOf("about", "system", "version", "kernel", "uname", "hardware", "model", "ram", "cpu", "abi", "info"),
    );

    fun icon(): ImageVector = when (this) {
        ACCOUNT -> Icons.Outlined.Person
        NETWORK -> Icons.Outlined.Wifi
        BLUETOOTH -> Icons.Outlined.Bluetooth
        APPEARANCE -> Icons.Outlined.Palette
        DISPLAYS -> Icons.Outlined.DesktopWindows
        SOUND -> Icons.Outlined.VolumeUp
        NOTIFICATIONS -> Icons.Outlined.Notifications
        POWER -> Icons.Outlined.Bolt
        KEYBOARD -> Icons.Outlined.Keyboard
        TERMINAL -> Icons.Outlined.Terminal
        STORAGE -> Icons.Outlined.Storage
        APPS -> Icons.Outlined.Apps
        PRIVACY -> Icons.Outlined.Security
        DATETIME -> Icons.Outlined.Schedule
        ACCESSIBILITY -> Icons.Outlined.AccessibilityNew
        ABOUT -> Icons.Outlined.Info
    }

    fun matches(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        return title.lowercase().contains(q) ||
            subtitle.lowercase().contains(q) ||
            keywords.any { it.contains(q) }
    }

    companion object {
        fun fromId(id: String?): LinuxSettingsCategory =
            entries.firstOrNull { it.id == id } ?: NETWORK
    }
}
