package app.simple.core.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.glance.color.ColorProvider
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

/**
 * ウィジェットの文字の共通仕様（android-tools docs/DESIGN.md）。
 * 背景は完全な透明。ライトモードは黒、ダークモードは白の文字。
 * Glance は端末のモードに合わせて色を切り替える（day/night の ColorProvider）。
 */
object WidgetText {
    val color: ColorProvider = ColorProvider(day = Color.Black, night = Color.White)

    fun style(size: TextUnit = 14.sp, bold: Boolean = false): TextStyle = TextStyle(
        color = color,
        fontSize = size,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontFamily = FontFamily("google-sans"),
    )

    /** 画像として描くウィジェット向け：今のモードでの文字色（ARGB）。ダークでは細い暗色の縁取りを付ける。 */
    fun isDark(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun argb(context: Context): Int = if (isDark(context)) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()

    /** ダークモードの縁取り（影）の色。ライトでは縁取りなし。 */
    fun outlineArgb(context: Context): Int = if (isDark(context)) 0xC8000000.toInt() else 0
}
