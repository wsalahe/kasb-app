package us.ci.kasb.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import us.ci.kasb.app.R

// The site's own tokens, read from https://kasb.us.ci/static/app.css
object Kasb {
    val Ink = Color(0xFF050507)
    val Ink2 = Color(0xFF0A0A0E)
    val Card = Color(0xFF0C0C11)
    val Card2 = Color(0xFF111118)
    val Line = Color(0xFF20202A)
    val Text = Color(0xFFF5F5F7)
    val Muted = Color(0xFF8B8B98)
    val Violet = Color(0xFF7B5CFA)
    val Good = Color(0xFF5EEAD4)
    val Bad = Color(0xFFF87171)
    val Warn = Color(0xFFFBBF24)
}

private val Anton = FontFamily(Font(R.font.anton, FontWeight.Normal))
private val Inter = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold),
)
private val Cairo = FontFamily(
    Font(R.font.cairo, FontWeight.Normal),
    Font(R.font.cairo, FontWeight.Bold),
    Font(R.font.cairo, FontWeight.Black),
)

private fun typography(arabic: Boolean): Typography {
    val body = if (arabic) Cairo else Inter
    val display = if (arabic) Cairo else Anton
    val displayWeight = if (arabic) FontWeight.Black else FontWeight.Normal
    return Typography(
        displayLarge = TextStyle(fontFamily = display, fontWeight = displayWeight, fontSize = 40.sp, lineHeight = 46.sp),
        displayMedium = TextStyle(fontFamily = display, fontWeight = displayWeight, fontSize = 32.sp, lineHeight = 38.sp),
        headlineSmall = TextStyle(fontFamily = display, fontWeight = displayWeight, fontSize = 24.sp, lineHeight = 30.sp),
        titleLarge = TextStyle(fontFamily = body, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = body, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp),
        bodyLarge = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontFamily = body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    )
}

@Composable
fun KasbTheme(arabic: Boolean, content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Kasb.Violet,
        onPrimary = Color.White,
        secondary = Kasb.Good,
        onSecondary = Kasb.Ink,
        background = Kasb.Ink,
        onBackground = Kasb.Text,
        surface = Kasb.Card,
        onSurface = Kasb.Text,
        surfaceVariant = Kasb.Card2,
        onSurfaceVariant = Kasb.Muted,
        outline = Kasb.Line,
        error = Kasb.Bad,
        onError = Kasb.Ink,
    )
    MaterialTheme(colorScheme = colors, typography = typography(arabic), content = content)
}
