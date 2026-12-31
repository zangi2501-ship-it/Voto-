package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class VotoPalette(
    val papel: Color,
    val card: Color,
    val pri: Color,
    val onPri: Color,
    val acc: Color,
    val txt: Color,
    val suave: Color,
    val linea: Color,
    val chip: Color,
    val sello: Color,
    val urna: Color,
    val ambar: Color,
    val okBg: Color,
    val avBg: Color,
    val avTx: Color,
    val erBg: Color,
    val erTx: Color,
    val foco: Color,
    val azBg: Color,
    val azTx: Color,
    val isDark: Boolean,
    val isHighContrast: Boolean
)

val LightPalette = VotoPalette(
    papel = Color(0xFFF2F1F7),
    card = Color(0xFFFFFFFF),
    pri = Color(0xFF1B1464),
    onPri = Color(0xFFFFFFFF),
    acc = Color(0xFF1B1464),
    txt = Color(0xFF16132E),
    suave = Color(0xFF5E5B78),
    linea = Color(0xFFDAD8E8),
    chip = Color(0xFFE6E4F2),
    sello = Color(0xFFB3202F),
    urna = Color(0xFF0E7A5A),
    ambar = Color(0xFFB45309),
    okBg = Color(0xFFE4F1EC),
    avBg = Color(0xFFFEF3C7),
    avTx = Color(0xFF78350F),
    erBg = Color(0xFFFEE2E2),
    erTx = Color(0xFF7F1D1D),
    foco = Color(0xFF4338CA),
    azBg = Color(0xFFDBE7FF),
    azTx = Color(0xFF1E3A8A),
    isDark = false,
    isHighContrast = false
)

val DarkPalette = VotoPalette(
    papel = Color(0xFF0E0C24),
    card = Color(0xFF19173D),
    pri = Color(0xFF3B33B0),
    onPri = Color(0xFFFFFFFF),
    acc = Color(0xFFC9C5FF),
    txt = Color(0xFFECEBFA),
    suave = Color(0xFFA6A3C8),
    linea = Color(0xFF2D2A5C),
    chip = Color(0xFF26235A),
    sello = Color(0xFFFF6B7A),
    urna = Color(0xFF34D399),
    ambar = Color(0xFFFBBF24),
    okBg = Color(0xFF0F2E27),
    avBg = Color(0xFF3A2A08),
    avTx = Color(0xFFFDE68A),
    erBg = Color(0xFF3B1218),
    erTx = Color(0xFFFECACA),
    foco = Color(0xFFA5B4FC),
    azBg = Color(0xFF1B2A5E),
    azTx = Color(0xFFBFD3FF),
    isDark = true,
    isHighContrast = false
)

val LightHighContrastPalette = LightPalette.copy(
    papel = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF),
    pri = Color(0xFF0F0A47),
    acc = Color(0xFF0F0A47),
    txt = Color(0xFF000000),
    suave = Color(0xFF262244),
    linea = Color(0xFF16132E),
    chip = Color(0xFFE0DEF2),
    sello = Color(0xFF8C0D1A),
    urna = Color(0xFF06543D),
    isHighContrast = true
)

val DarkHighContrastPalette = DarkPalette.copy(
    papel = Color(0xFF000000),
    card = Color(0xFF0E0C24),
    pri = Color(0xFF564CE0),
    acc = Color(0xFFFFFFFF),
    txt = Color(0xFFFFFFFF),
    suave = Color(0xFFE0DEFF),
    linea = Color(0xFFC9C5FF),
    chip = Color(0xFF2E2A70),
    sello = Color(0xFFFF8F9B),
    urna = Color(0xFF6EE7B7),
    isHighContrast = true
)
