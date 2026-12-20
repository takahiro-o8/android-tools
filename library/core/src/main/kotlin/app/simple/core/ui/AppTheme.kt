package app.simple.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * 全アプリ共通のテーマ（android-tools docs/DESIGN.md）。
 * - Material 3 Expressive（スプリング系モーション）を適用する。
 * - 色は端末の壁紙から作る Dynamic Color。ライトは白、ダークは黒の背景。
 * - ライト・ダークは常に端末に合わせる（アプリ内のテーマ設定は持たない）。
 * - 文字は Pixel の Google Sans。無い端末では標準の sans-serif になる。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = if (dark) {
        dynamicDarkColorScheme(context).copy(background = Color.Black, surface = Color.Black)
    } else {
        dynamicLightColorScheme(context).copy(background = Color.White, surface = Color.White)
    }
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        typography = AppTypography,
    ) {
        // MaterialExpressiveTheme はパレットを設定するだけ。Surface を持たない画面にも前景色を供給する。
        // 壁紙を表示する Launcher のホームを覆わないよう背景は描かない。
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
    }
}

/** Pixel の Google Sans（端末に無ければ標準の書体）。 */
val GoogleSans: FontFamily = FontFamily(
    Font(DeviceFontFamilyName("google-sans"), FontWeight.Normal),
    Font(DeviceFontFamilyName("google-sans-medium"), FontWeight.Medium),
    Font(DeviceFontFamilyName("google-sans"), FontWeight.Bold),
)

private fun TextStyle.sans() = copy(fontFamily = GoogleSans)

val AppTypography: Typography = Typography().let { t ->
    Typography(
        displayLarge = t.displayLarge.sans(), displayMedium = t.displayMedium.sans(), displaySmall = t.displaySmall.sans(),
        headlineLarge = t.headlineLarge.sans(), headlineMedium = t.headlineMedium.sans(), headlineSmall = t.headlineSmall.sans(),
        titleLarge = t.titleLarge.sans(), titleMedium = t.titleMedium.sans(), titleSmall = t.titleSmall.sans(),
        bodyLarge = t.bodyLarge.sans(), bodyMedium = t.bodyMedium.sans(), bodySmall = t.bodySmall.sans(),
        labelLarge = t.labelLarge.sans(), labelMedium = t.labelMedium.sans(), labelSmall = t.labelSmall.sans(),
    )
}
