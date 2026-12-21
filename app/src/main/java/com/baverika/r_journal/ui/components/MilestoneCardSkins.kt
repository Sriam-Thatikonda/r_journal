package com.baverika.r_journal.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.baverika.r_journal.data.model.MilestoneStats
import com.baverika.r_journal.ui.theme.AppTheme

enum class MilestoneCardSkin(
    val displayName: String,
    val swatchPrimary: Color,
    val swatchSecondary: Color
) {
    AURORA(
        displayName = "Aurora",
        swatchPrimary = Color(0xFF7C5CFF),
        swatchSecondary = Color(0xFF2CE6C5)
    ),
    OBSIDIAN_GOLD(
        displayName = "Obsidian",
        swatchPrimary = Color(0xFFE6C687),
        swatchSecondary = Color(0xFF1D1B18)
    ),
    EDITORIAL_PAPER(
        displayName = "Paper",
        swatchPrimary = Color(0xFF2B5B4A),
        swatchSecondary = Color(0xFFC87D55)
    ),
    OCEAN_GLASS(
        displayName = "Ocean",
        swatchPrimary = Color(0xFF38BDF8),
        swatchSecondary = Color(0xFF818CF8)
    );

    companion object {
        fun defaultForAppTheme(appTheme: AppTheme): MilestoneCardSkin = when (appTheme) {
            AppTheme.IVORY -> EDITORIAL_PAPER
            AppTheme.OCEAN -> OCEAN_GLASS
            AppTheme.OBSIDIAN -> OBSIDIAN_GOLD
            AppTheme.SPACE -> AURORA
        }
    }
}

@Immutable
data class MilestoneSkinPalette(
    val isDark: Boolean,
    val useEditorialSerif: Boolean,
    val canvasBaseTop: Color,
    val canvasBaseBottom: Color,
    val meshOrbPrimary: Color,
    val meshOrbSecondary: Color,
    val meshOrbTertiary: Color,
    val dotGridColor: Color,
    val watermarkColor: Color,
    val tileFill: Color,
    val tileElevatedFill: Color,
    val borderSubtle: Color,
    val borderGradientStart: Color,
    val borderGradientEnd: Color,
    val pillFill: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val ringTrack: Color,
    val barInactive: Color,
    val foilHighlight: Color,
    val dividerColor: Color
)

fun paletteForSkin(skin: MilestoneCardSkin): MilestoneSkinPalette = when (skin) {
    MilestoneCardSkin.AURORA -> MilestoneSkinPalette(
        isDark = true,
        useEditorialSerif = false,
        canvasBaseTop = Color(0xFF0A0D1C),
        canvasBaseBottom = Color(0xFF05070F),
        meshOrbPrimary = Color(0x667C5CFF),
        meshOrbSecondary = Color(0x4D2CE6C5),
        meshOrbTertiary = Color(0x40F472B6),
        dotGridColor = Color(0x18FFFFFF),
        watermarkColor = Color(0x0DFFFFFF),
        tileFill = Color(0x14FFFFFF),
        tileElevatedFill = Color(0x1FFFFFFF),
        borderSubtle = Color(0x22FFFFFF),
        borderGradientStart = Color(0x99A78BFA),
        borderGradientEnd = Color(0x662CE6C5),
        pillFill = Color(0x22FFFFFF),
        onSurface = Color(0xFFF8FAFC),
        onSurfaceMuted = Color(0xB3CBD5E1),
        accentPrimary = Color(0xFFA78BFA),
        accentSecondary = Color(0xFF2CE6C5),
        accentTertiary = Color(0xFFF472B6),
        ringTrack = Color(0x24FFFFFF),
        barInactive = Color(0x26CBD5E1),
        foilHighlight = Color(0x38FFFFFF),
        dividerColor = Color(0x1FFFFFFF)
    )

    MilestoneCardSkin.OBSIDIAN_GOLD -> MilestoneSkinPalette(
        isDark = true,
        useEditorialSerif = true,
        canvasBaseTop = Color(0xFF141312),
        canvasBaseBottom = Color(0xFF080808),
        meshOrbPrimary = Color(0x40E6C687),
        meshOrbSecondary = Color(0x269F7A3E),
        meshOrbTertiary = Color(0x1AD4A373),
        dotGridColor = Color(0x12E6C687),
        watermarkColor = Color(0x0DE6C687),
        tileFill = Color(0x10FFFFFF),
        tileElevatedFill = Color(0x17E6C687),
        borderSubtle = Color(0x26E6C687),
        borderGradientStart = Color(0xB3E6C687),
        borderGradientEnd = Color(0x40B58E4C),
        pillFill = Color(0x1FE6C687),
        onSurface = Color(0xFFFDF8EE),
        onSurfaceMuted = Color(0xB3D6C7AC),
        accentPrimary = Color(0xFFE6C687),
        accentSecondary = Color(0xFFF2DFB3),
        accentTertiary = Color(0xFFC99B63),
        ringTrack = Color(0x26E6C687),
        barInactive = Color(0x29E6C687),
        foilHighlight = Color(0x36F2DFB3),
        dividerColor = Color(0x24E6C687)
    )

    MilestoneCardSkin.EDITORIAL_PAPER -> MilestoneSkinPalette(
        isDark = false,
        useEditorialSerif = true,
        canvasBaseTop = Color(0xFFFAF6EE),
        canvasBaseBottom = Color(0xFFF1EADF),
        meshOrbPrimary = Color(0x302B5B4A),
        meshOrbSecondary = Color(0x29C87D55),
        meshOrbTertiary = Color(0x20D4A373),
        dotGridColor = Color(0x14262018),
        watermarkColor = Color(0x0C2B5B4A),
        tileFill = Color(0xB8FFFFFF),
        tileElevatedFill = Color(0xE6FFFFFF),
        borderSubtle = Color(0x1F262018),
        borderGradientStart = Color(0x662B5B4A),
        borderGradientEnd = Color(0x55C87D55),
        pillFill = Color(0x1A2B5B4A),
        onSurface = Color(0xFF1D1915),
        onSurfaceMuted = Color(0xFF665D52),
        accentPrimary = Color(0xFF2B5B4A),
        accentSecondary = Color(0xFFC87D55),
        accentTertiary = Color(0xFF7B614B),
        ringTrack = Color(0x1A1D1915),
        barInactive = Color(0x241D1915),
        foilHighlight = Color(0x50FFFFFF),
        dividerColor = Color(0x1C1D1915)
    )

    MilestoneCardSkin.OCEAN_GLASS -> MilestoneSkinPalette(
        isDark = true,
        useEditorialSerif = false,
        canvasBaseTop = Color(0xFF071B2C),
        canvasBaseBottom = Color(0xFF030E18),
        meshOrbPrimary = Color(0x5938BDF8),
        meshOrbSecondary = Color(0x47818CF8),
        meshOrbTertiary = Color(0x332DD4BF),
        dotGridColor = Color(0x1667E8F9),
        watermarkColor = Color(0x0EBAE6FD),
        tileFill = Color(0x16E0F2FE),
        tileElevatedFill = Color(0x24E0F2FE),
        borderSubtle = Color(0x2867E8F9),
        borderGradientStart = Color(0x9938BDF8),
        borderGradientEnd = Color(0x66818CF8),
        pillFill = Color(0x2467E8F9),
        onSurface = Color(0xFFF0F9FF),
        onSurfaceMuted = Color(0xB3BAE6FD),
        accentPrimary = Color(0xFF38BDF8),
        accentSecondary = Color(0xFF2DD4BF),
        accentTertiary = Color(0xFF818CF8),
        ringTrack = Color(0x26BAE6FD),
        barInactive = Color(0x29BAE6FD),
        foilHighlight = Color(0x38E0F2FE),
        dividerColor = Color(0x2267E8F9)
    )
}

internal data class MilestonePersona(
    val title: String,
    val tagline: String
)

/**
 * Classifies the writer's year into a concise editorial persona badge.
 */
internal fun resolveMilestonePersona(stats: MilestoneStats): MilestonePersona {
    val consistency = if (stats.totalDaysInPeriod > 0) {
        stats.totalDaysJournaled.toFloat() / stats.totalDaysInPeriod.toFloat()
    } else {
        0f
    }

    return when {
        stats.totalDaysJournaled == 0 && stats.totalWordsWritten == 0 -> {
            MilestonePersona(
                title = "Fresh Chapter",
                tagline = "Every story begins with a single line"
            )
        }
        stats.totalWordsWritten >= 25_000 -> {
            MilestonePersona(
                title = "Storyteller",
                tagline = "Deep reflection crafted in long-form ink"
            )
        }
        consistency >= 0.45f || stats.longestStreakDays >= 21 -> {
            MilestonePersona(
                title = "Daily Anchor",
                tagline = "Unwavering rhythm across the seasons"
            )
        }
        (stats.totalImagesAttached + stats.totalAudioNotesRecorded) >= 20 -> {
            MilestonePersona(
                title = "Memory Keeper",
                tagline = "Saving moments in words, frames & voice"
            )
        }
        stats.totalWordsWritten >= 3_000 || stats.totalDaysJournaled >= 15 -> {
            MilestonePersona(
                title = "Steady Chronicler",
                tagline = "Turning ordinary days into lasting pages"
            )
        }
        else -> {
            MilestonePersona(
                title = "Quiet Observer",
                tagline = "Thoughtful pauses captured when it mattered"
            )
        }
    }
}
