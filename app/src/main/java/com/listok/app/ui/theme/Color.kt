package com.listok.app.ui.theme

import androidx.compose.ui.graphics.Color

// Основная тёмная палитра — глубокий лесной зелёный + лаймовый акцент
val Ink = Color(0xFF0A0F0A)
val InkElevated = Color(0xFF101710)
val SurfaceDark = Color(0xFF141C12)
val SurfaceDarkHigh = Color(0xFF1A2417)
val BorderDark = Color(0xFF273322)

val Lime = Color(0xFFCDF07A)
val LimeDeep = Color(0xFF9FCB4F)
val LimeInk = Color(0xFF1A2409)
val LimeMuted = Color(0xFF2B3A1D)

val TextPrimary = Color(0xFFF2F5EC)
val TextSecondary = Color(0xFFA2AE98)

val Peach = Color(0xFFF0A98A)
val PeachInk = Color(0xFF3A241B)
val PeachSoft = Color(0xFFF6C9B4)

// Светлая палитра (на будущее, в MVP не используется)
val Milky = Color(0xFFFAF6EE)
val MilkySurface = Color(0xFFFFFDF8)
val Sage = Color(0xFFE3EAD9)
val SageDeep = Color(0xFFCEDCC3)
val Forest = Color(0xFF1E2B1B)
val ForestSoft = Color(0xFF5A6B55)
val Green = Color(0xFF4A7A4F)
val GreenContainer = Color(0xFFD8E8D4)
val Terracotta = Color(0xFFB96A4B)
val TerracottaSoft = Color(0xFFF7E3D9)
val Honey = Color(0xFFF0D48A)
val HoneySoft = Color(0xFFFAEFD2)

/**
 * Акцентный цвет и согласованная с ним тёмная палитра.
 * Фон, поверхности, границы и контейнеры подобраны в той же гамме,
 * что и исходный лаймово-зелёный вариант.
 */
data class AccentOption(
    val key: String,
    val title: String,
    val color: Color,
    val onAccent: Color,
    val container: Color,
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val border: Color,
)

val AccentOptions = listOf(
    AccentOption(
        key = "lime",
        title = "Лайм",
        color = Lime,
        onAccent = LimeInk,
        container = LimeMuted,
        background = Ink,
        surface = SurfaceDark,
        surfaceHigh = SurfaceDarkHigh,
        border = BorderDark,
    ),
    AccentOption(
        key = "mint",
        title = "Мята",
        color = Color(0xFF8FE6B4),
        onAccent = Color(0xFF0C2115),
        container = Color(0xFF1D3A2A),
        background = Color(0xFF08110C),
        surface = Color(0xFF101C15),
        surfaceHigh = Color(0xFF16241B),
        border = Color(0xFF24382C),
    ),
    AccentOption(
        key = "sky",
        title = "Небо",
        color = Color(0xFF8FCBF7),
        onAccent = Color(0xFF081521),
        container = Color(0xFF1B3048),
        background = Color(0xFF080E14),
        surface = Color(0xFF101A21),
        surfaceHigh = Color(0xFF15222B),
        border = Color(0xFF233645),
    ),
    AccentOption(
        key = "lavender",
        title = "Лаванда",
        color = Color(0xFFC8BAFF),
        onAccent = Color(0xFF150F26),
        container = Color(0xFF2C2547),
        background = Color(0xFF0C0A14),
        surface = Color(0xFF151120),
        surfaceHigh = Color(0xFF1C172A),
        border = Color(0xFF2E2842),
    ),
    AccentOption(
        key = "sunset",
        title = "Закат",
        color = Color(0xFFFFB27C),
        onAccent = Color(0xFF241207),
        container = Color(0xFF3A2416),
        background = Color(0xFF120D09),
        surface = Color(0xFF1C1510),
        surfaceHigh = Color(0xFF241B15),
        border = Color(0xFF38291F),
    ),
)

fun accentOption(key: String?): AccentOption =
    AccentOptions.firstOrNull { it.key == key } ?: AccentOptions.first()
