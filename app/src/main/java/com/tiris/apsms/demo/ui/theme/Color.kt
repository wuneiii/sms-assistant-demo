package com.tiris.apsms.demo.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand palette: calm teal for trust, warm paper neutrals for a personal-assistant feel.
internal val Teal600 = Color(0xFF0F766E)
internal val Teal700 = Color(0xFF115E59)
internal val Teal100 = Color(0xFFD5F2EC)
internal val Teal900 = Color(0xFF0B3D39)
internal val Teal300 = Color(0xFF5EDBC8)

internal val Amber600 = Color(0xFFB45309)
internal val Amber700 = Color(0xFF92400E)
internal val Amber100 = Color(0xFFFFF1D6)
internal val Amber300 = Color(0xFFF6C15C)

internal val Blue600 = Color(0xFF2563EB)
internal val Blue700 = Color(0xFF1D4ED8)
internal val Blue100 = Color(0xFFE8F0FF)
internal val Blue300 = Color(0xFF9CC0FF)

internal val Coral600 = Color(0xFFC13434)
internal val Coral100 = Color(0xFFFCE7E5)
internal val Coral300 = Color(0xFFFF9D95)
internal val Coral900 = Color(0xFF7A1D1D)

internal val Emerald500 = Color(0xFF0E9F6E)
internal val Emerald100 = Color(0xFFE3F8EE)
internal val Emerald300 = Color(0xFF6EE7B7)
internal val Emerald900 = Color(0xFF0F4030)

internal val Slate600 = Color(0xFF64748B)
internal val Slate100 = Color(0xFFF0F2F6)
internal val Slate300 = Color(0xFFB7C0CC)

private val HeroStartLight = Color(0xFF0D6E65)
private val HeroEndLight = Color(0xFF0A4642)
private val HeroStartDark = Color(0xFF0B5C55)
private val HeroEndDark = Color(0xFF082F2D)

/**
 * Semantic accent colors used across the SMS assistant cards.
 * Kept separate from [androidx.compose.material3.ColorScheme] so each SMS level
 * keeps a consistent, recognizable tone in both light and dark themes.
 */
data class SmsAccentColors(
    val urgent: Color,
    val onUrgentSoft: Color,
    val urgentSoft: Color,
    val todo: Color,
    val onTodoSoft: Color,
    val todoSoft: Color,
    val notice: Color,
    val onNoticeSoft: Color,
    val noticeSoft: Color,
    val muted: Color,
    val mutedSoft: Color,
    val success: Color,
    val successSoft: Color,
    val onSuccessSoft: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val heroGlass: Color,
)

val LightSmsAccentColors = SmsAccentColors(
    urgent = Coral600,
    onUrgentSoft = Coral900,
    urgentSoft = Coral100,
    todo = Amber600,
    onTodoSoft = Amber700,
    todoSoft = Amber100,
    notice = Blue600,
    onNoticeSoft = Blue700,
    noticeSoft = Blue100,
    muted = Slate600,
    mutedSoft = Slate100,
    success = Emerald500,
    successSoft = Emerald100,
    onSuccessSoft = Emerald900,
    heroStart = HeroStartLight,
    heroEnd = HeroEndLight,
    onHero = Color.White,
    onHeroMuted = Color.White.copy(alpha = 0.86f),
    heroGlass = Color.White.copy(alpha = 0.15f),
)

val DarkSmsAccentColors = SmsAccentColors(
    urgent = Coral300,
    onUrgentSoft = Color(0xFFFFDAD5),
    urgentSoft = Color(0xFF4A1D1D),
    todo = Amber300,
    onTodoSoft = Color(0xFFFFE7BE),
    todoSoft = Color(0xFF43300B),
    notice = Blue300,
    onNoticeSoft = Color(0xFFD6E3FF),
    noticeSoft = Color(0xFF1B2F5A),
    muted = Slate300,
    mutedSoft = Color(0xFF2A3138),
    success = Emerald300,
    successSoft = Color(0xFF123B2E),
    onSuccessSoft = Color(0xFFB7F5D8),
    heroStart = HeroStartDark,
    heroEnd = HeroEndDark,
    onHero = Color(0xFFF2FFFC),
    onHeroMuted = Color(0xFFF2FFFC).copy(alpha = 0.84f),
    heroGlass = Color.White.copy(alpha = 0.13f),
)

val LocalSmsAccentColors = staticCompositionLocalOf { LightSmsAccentColors }
