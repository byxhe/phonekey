package com.phonekey.ui.skin

/** Colors (ARGB) and keycap shape for the on-screen keys and trackpad. */
data class Skin(
    val id: String,
    val name: String,
    val dark: Boolean,
    val background: Int,
    val onBackground: Int,
    val accent: Int,
    val padFace: Int,
    val padFaceBottom: Int,
    val padEdge: Int,
    val padText: Int,
    val keyFace: Int,
    val keySide: Int,
    val modFace: Int,
    val modSide: Int,
    val specialFace: Int,
    val specialSide: Int,
    val keyText: Int,
    val specialText: Int,
    val keySubText: Int,
    val keyPressed: Int,
    val radiusDp: Float,
    /** Keycap height: 0 is flat, more looks like a mechanical key that sinks when pressed. */
    val depthDp: Float,
    /** A lighter dish in the middle of each keycap. */
    val dish: Boolean = false,
    /** Rainbow edges that follow the key's position, like a gaming keyboard's backlight. */
    val rgb: Boolean = false,
)

object Skins {
    val BASIC = Skin(
        id = "basic", name = "기본", dark = false,
        background = 0xFFE9EDF1.toInt(), onBackground = 0xFF1B1F24.toInt(), accent = 0xFF1F5FD6.toInt(),
        padFace = 0xFFFFFFFF.toInt(), padFaceBottom = 0xFFF6F8FA.toInt(), padEdge = 0xFFC5CDD6.toInt(), padText = 0xFF8A94A0.toInt(),
        keyFace = 0xFFFFFFFF.toInt(), keySide = 0xFFC9D1DA.toInt(),
        modFace = 0xFFD5DCE4.toInt(), modSide = 0xFFAEB8C3.toInt(),
        specialFace = 0xFF1F5FD6.toInt(), specialSide = 0xFF174AA8.toInt(),
        keyText = 0xFF1B1F24.toInt(), specialText = 0xFFFFFFFF.toInt(), keySubText = 0xFF1F5FD6.toInt(),
        keyPressed = 0xFFBFD3F7.toInt(), radiusDp = 7f, depthDp = 1.5f,
    )

    val DARK = Skin(
        id = "dark", name = "다크", dark = true,
        background = 0xFF111214.toInt(), onBackground = 0xFFE8EAED.toInt(), accent = 0xFF8AB4F8.toInt(),
        padFace = 0xFF1E1F23.toInt(), padFaceBottom = 0xFF1A1B1E.toInt(), padEdge = 0xFF33353B.toInt(), padText = 0xFF6F747C.toInt(),
        keyFace = 0xFF2C2E33.toInt(), keySide = 0xFF1B1C20.toInt(),
        modFace = 0xFF3A3D44.toInt(), modSide = 0xFF24262B.toInt(),
        specialFace = 0xFF8AB4F8.toInt(), specialSide = 0xFF5C84C4.toInt(),
        keyText = 0xFFE8EAED.toInt(), specialText = 0xFF0B1B33.toInt(), keySubText = 0xFF8AB4F8.toInt(),
        keyPressed = 0xFF4A4E57.toInt(), radiusDp = 7f, depthDp = 1.5f,
    )

    /** Retro beige keycaps with gray modifiers and an orange Enter/Esc on a dark metal plate. */
    val MECHANICAL = Skin(
        id = "mechanical", name = "기계식", dark = true,
        background = 0xFF34383D.toInt(), onBackground = 0xFFE9E3D5.toInt(), accent = 0xFFE0703A.toInt(),
        padFace = 0xFF5A6068.toInt(), padFaceBottom = 0xFF454A51.toInt(), padEdge = 0xFF24272B.toInt(), padText = 0xFFB9BEC4.toInt(),
        keyFace = 0xFFEDE6D6.toInt(), keySide = 0xFFB7AD95.toInt(),
        modFace = 0xFFA8A398.toInt(), modSide = 0xFF706B61.toInt(),
        specialFace = 0xFFE0703A.toInt(), specialSide = 0xFF9E4A22.toInt(),
        keyText = 0xFF2A2825.toInt(), specialText = 0xFFFFF4EA.toInt(), keySubText = 0xFFB0552A.toInt(),
        keyPressed = 0xFFD9D1BE.toInt(), radiusDp = 5f, depthDp = 5f, dish = true,
    )

    val GAMING = Skin(
        id = "gaming", name = "게이밍 RGB", dark = true,
        background = 0xFF07070B.toInt(), onBackground = 0xFFE6E6FF.toInt(), accent = 0xFF00E5FF.toInt(),
        padFace = 0xFF101019.toInt(), padFaceBottom = 0xFF0B0B12.toInt(), padEdge = 0xFF00E5FF.toInt(), padText = 0xFF5D5D7A.toInt(),
        keyFace = 0xFF16161F.toInt(), keySide = 0xFF050507.toInt(),
        modFace = 0xFF1C1C27.toInt(), modSide = 0xFF050507.toInt(),
        specialFace = 0xFF1C1C27.toInt(), specialSide = 0xFF050507.toInt(),
        keyText = 0xFFE6E6FF.toInt(), specialText = 0xFFE6E6FF.toInt(), keySubText = 0xFF9D8CFF.toInt(),
        keyPressed = 0xFF2A2A3A.toInt(), radiusDp = 6f, depthDp = 3f, rgb = true,
    )

    val all = listOf(BASIC, DARK, MECHANICAL, GAMING)

    fun byId(id: String?): Skin = all.firstOrNull { it.id == id } ?: BASIC
}
