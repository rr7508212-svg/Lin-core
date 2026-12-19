package com.example.core.keyboard

enum class PcSpecialKey {
    CHAR,
    ENTER,
    BACKSPACE,
    DELETE,
    TAB,
    ESCAPE,
    ARROW_UP,
    ARROW_DOWN,
    ARROW_LEFT,
    ARROW_RIGHT,
    HOME,
    END,
    PAGE_UP,
    PAGE_DOWN,
    F1, F2, F3, F4, F5, F6, F7, F8, F9, F10, F11, F12,
    SUPER,
}

data class PcKeyEvent(
    val key: PcSpecialKey,
    val char: Char? = null,
    val ctrl: Boolean = false,
    val alt: Boolean = false,
    val shift: Boolean = false,
    val superKey: Boolean = false,
) {
    /** Maps key event to standard X11 KeySym for RFB/VNC Linux desktop forwarding. */
    fun toX11KeySym(): Int = when (key) {
        PcSpecialKey.ENTER -> 0xFF0D
        PcSpecialKey.BACKSPACE -> 0xFF08
        PcSpecialKey.DELETE -> 0xFFFF
        PcSpecialKey.TAB -> 0xFF09
        PcSpecialKey.ESCAPE -> 0xFF1B
        PcSpecialKey.ARROW_UP -> 0xFF52
        PcSpecialKey.ARROW_DOWN -> 0xFF54
        PcSpecialKey.ARROW_LEFT -> 0xFF51
        PcSpecialKey.ARROW_RIGHT -> 0xFF53
        PcSpecialKey.HOME -> 0xFF50
        PcSpecialKey.END -> 0xFF57
        PcSpecialKey.PAGE_UP -> 0xFF55
        PcSpecialKey.PAGE_DOWN -> 0xFF56
        PcSpecialKey.F1 -> 0xFFBE
        PcSpecialKey.F2 -> 0xFFBF
        PcSpecialKey.F3 -> 0xFFC0
        PcSpecialKey.F4 -> 0xFFC1
        PcSpecialKey.F5 -> 0xFFC2
        PcSpecialKey.F6 -> 0xFFC3
        PcSpecialKey.F7 -> 0xFFC4
        PcSpecialKey.F8 -> 0xFFC5
        PcSpecialKey.F9 -> 0xFFC6
        PcSpecialKey.F10 -> 0xFFC7
        PcSpecialKey.F11 -> 0xFFC8
        PcSpecialKey.F12 -> 0xFFC9
        PcSpecialKey.SUPER -> 0xFFEB
        PcSpecialKey.CHAR -> char?.code ?: 0
    }
}

data class PcKeyboardState(
    val visible: Boolean = false,
    val showFunctionRow: Boolean = true,
    val ctrl: Boolean = false,
    val alt: Boolean = false,
    val shift: Boolean = false,
    val capsLock: Boolean = false,
    val superKey: Boolean = false,
)
