package ai.skydive.agent.ui.theme

/** Minimal palette spec shim used only by HoloGlassOverlayView.kt. */
data class SkydivePaletteSpec(
    val id: String,
    val glassTopRgb: Triple<Int, Int, Int>,
    val glassMidRgb: Triple<Int, Int, Int>,
    val glassBotRgb: Triple<Int, Int, Int>,
    val glassRimAccentRgb: Triple<Int, Int, Int>
)

private val DefaultPalette = SkydivePaletteSpec(
    id = "aura_glass",
    glassTopRgb = Triple(24, 32, 48),
    glassMidRgb = Triple(16, 22, 34),
    glassBotRgb = Triple(10, 14, 24),
    glassRimAccentRgb = Triple(96, 165, 250)
)

fun resolveSkydivePalette(paletteId: String): SkydivePaletteSpec = DefaultPalette.copy(
    id = paletteId.ifBlank { DefaultPalette.id }
)
