package com.example.fivecardsrummy.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color

data class BackgroundPaletteOption(
    val id: String,
    val name: String,
    val subtitle: String,
    val darkSlate: Color,
    val deepCasino: Color,
    val cardSlate: Color
)

data class AccentPaletteOption(
    val id: String,
    val name: String,
    val primary: Color,
    val amber: Color,
    val muted: Color
)

data class SignatureThemePreset(
    val id: String,
    val name: String,
    val tagline: String,
    val backgroundId: String,
    val accentId: String
)

data class ThemePaletteSelection(
    val backgroundId: String = PremiumPalettes.DEFAULT_BG_ID,
    val accentId: String = PremiumPalettes.DEFAULT_ACCENT_ID
) {
    fun resolveBackground(): BackgroundPaletteOption =
        PremiumPalettes.backgrounds.firstOrNull { it.id == backgroundId }
            ?: PremiumPalettes.backgrounds.first()

    fun resolveAccent(): AccentPaletteOption =
        PremiumPalettes.accents.firstOrNull { it.id == accentId }
            ?: PremiumPalettes.accents.first()
}

object PremiumPalettes {
    const val DEFAULT_BG_ID = "midnight_slate"
    const val DEFAULT_ACCENT_ID = "imperial_gold"

    val backgrounds: List<BackgroundPaletteOption> = listOf(
        BackgroundPaletteOption(
            id = "midnight_slate",
            name = "Midnight Slate",
            subtitle = "Classic casino navy",
            darkSlate = Color(0xFF0F172A),
            deepCasino = Color(0xFF0B1319),
            cardSlate = Color(0xFF1E293B)
        ),
        BackgroundPaletteOption(
            id = "emerald_felt",
            name = "Emerald Felt",
            subtitle = "Monte Carlo table",
            darkSlate = Color(0xFF071E18),
            deepCasino = Color(0xFF041410),
            cardSlate = Color(0xFF11322A)
        ),
        BackgroundPaletteOption(
            id = "royal_burgundy",
            name = "Royal Burgundy",
            subtitle = "Velvet parlor wine",
            darkSlate = Color(0xFF1E0C14),
            deepCasino = Color(0xFF14070C),
            cardSlate = Color(0xFF331724)
        ),
        BackgroundPaletteOption(
            id = "carbon_onyx",
            name = "Carbon Onyx",
            subtitle = "Pure obsidian dark",
            darkSlate = Color(0xFF121216),
            deepCasino = Color(0xFF09090B),
            cardSlate = Color(0xFF22222A)
        ),
        BackgroundPaletteOption(
            id = "sapphire_night",
            name = "Sapphire Night",
            subtitle = "Deep cobalt lounge",
            darkSlate = Color(0xFF0B1630),
            deepCasino = Color(0xFF060D1E),
            cardSlate = Color(0xFF16264D)
        ),
        BackgroundPaletteOption(
            id = "velvet_plum",
            name = "Velvet Plum",
            subtitle = "Amethyst VIP suite",
            darkSlate = Color(0xFF170E26),
            deepCasino = Color(0xFF0E0818),
            cardSlate = Color(0xFF291A42)
        ),
        BackgroundPaletteOption(
            id = "dark_espresso",
            name = "Dark Espresso",
            subtitle = "Mahogany club room",
            darkSlate = Color(0xFF1C120C),
            deepCasino = Color(0xFF110B07),
            cardSlate = Color(0xFF302016)
        ),
        BackgroundPaletteOption(
            id = "abyssal_teal",
            name = "Abyssal Teal",
            subtitle = "Deep ocean slate",
            darkSlate = Color(0xFF081D26),
            deepCasino = Color(0xFF041218),
            cardSlate = Color(0xFF123342)
        )
    )

    val accents: List<AccentPaletteOption> = listOf(
        AccentPaletteOption(
            id = "imperial_gold",
            name = "Imperial Gold",
            primary = Color(0xFFFFD700),
            amber = Color(0xFFFFC107),
            muted = Color(0xFFD4AF37)
        ),
        AccentPaletteOption(
            id = "champagne_gold",
            name = "Champagne",
            primary = Color(0xFFF6DC8A),
            amber = Color(0xFFEBC663),
            muted = Color(0xFFC7A145)
        ),
        AccentPaletteOption(
            id = "rose_gold",
            name = "Rose Gold",
            primary = Color(0xFFF9A8B8),
            amber = Color(0xFFF472B6),
            muted = Color(0xFFD4808E)
        ),
        AccentPaletteOption(
            id = "sunset_copper",
            name = "Sunset Copper",
            primary = Color(0xFFFB923C),
            amber = Color(0xFFF97316),
            muted = Color(0xFFC26D2D)
        ),
        AccentPaletteOption(
            id = "emerald_mint",
            name = "Emerald Mint",
            primary = Color(0xFF34D399),
            amber = Color(0xFF10B981),
            muted = Color(0xFF059669)
        ),
        AccentPaletteOption(
            id = "ice_sapphire",
            name = "Ice Sapphire",
            primary = Color(0xFF38BDF8),
            amber = Color(0xFF0EA5E9),
            muted = Color(0xFF0284C7)
        ),
        AccentPaletteOption(
            id = "royal_amethyst",
            name = "Royal Orchid",
            primary = Color(0xFFD8B4FE),
            amber = Color(0xFFC084FC),
            muted = Color(0xFFA855F7)
        ),
        AccentPaletteOption(
            id = "platinum_silver",
            name = "Platinum",
            primary = Color(0xFFE2E8F0),
            amber = Color(0xFFCBD5E1),
            muted = Color(0xFF94A3B8)
        )
    )

    val signaturePresets: List<SignatureThemePreset> = listOf(
        SignatureThemePreset(
            id = "royal_casino",
            name = "Royal Casino",
            tagline = "Signature Midnight & Gold",
            backgroundId = "midnight_slate",
            accentId = "imperial_gold"
        ),
        SignatureThemePreset(
            id = "monte_carlo",
            name = "Monte Carlo",
            tagline = "Emerald Felt & Champagne",
            backgroundId = "emerald_felt",
            accentId = "champagne_gold"
        ),
        SignatureThemePreset(
            id = "obsidian_rose",
            name = "Obsidian Rose",
            tagline = "Carbon Onyx & Rose Gold",
            backgroundId = "carbon_onyx",
            accentId = "rose_gold"
        ),
        SignatureThemePreset(
            id = "imperial_velvet",
            name = "Imperial Velvet",
            tagline = "Burgundy & Imperial Gold",
            backgroundId = "royal_burgundy",
            accentId = "imperial_gold"
        ),
        SignatureThemePreset(
            id = "sapphire_lounge",
            name = "Sapphire Lounge",
            tagline = "Cobalt Night & Ice Blue",
            backgroundId = "sapphire_night",
            accentId = "ice_sapphire"
        ),
        SignatureThemePreset(
            id = "amethyst_vip",
            name = "Amethyst VIP",
            tagline = "Velvet Plum & Orchid",
            backgroundId = "velvet_plum",
            accentId = "royal_amethyst"
        ),
        SignatureThemePreset(
            id = "espresso_club",
            name = "Espresso Club",
            tagline = "Mahogany & Sunset Copper",
            backgroundId = "dark_espresso",
            accentId = "sunset_copper"
        ),
        SignatureThemePreset(
            id = "jade_dynasty",
            name = "Jade Dynasty",
            tagline = "Abyssal Teal & Mint",
            backgroundId = "abyssal_teal",
            accentId = "emerald_mint"
        )
    )
}

object ThemePaletteStore {
    private const val PREFS_NAME = "five_card_rummy_prefs"
    private const val KEY_THEME_BG_ID = "theme_palette_bg_id"
    private const val KEY_THEME_ACCENT_ID = "theme_palette_accent_id"

    fun loadSelection(context: Context): ThemePaletteSelection {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val bgId = prefs.getString(KEY_THEME_BG_ID, PremiumPalettes.DEFAULT_BG_ID)
            ?: PremiumPalettes.DEFAULT_BG_ID
        val accentId = prefs.getString(KEY_THEME_ACCENT_ID, PremiumPalettes.DEFAULT_ACCENT_ID)
            ?: PremiumPalettes.DEFAULT_ACCENT_ID
        return ThemePaletteSelection(backgroundId = bgId, accentId = accentId)
    }

    fun loadAndApply(context: Context): ThemePaletteSelection {
        val selection = loadSelection(context)
        AppColors.applySelection(selection)
        return selection
    }

    fun saveAndApply(context: Context, selection: ThemePaletteSelection) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_THEME_BG_ID, selection.backgroundId)
            .putString(KEY_THEME_ACCENT_ID, selection.accentId)
            .apply()
        AppColors.applySelection(selection)
    }
}
