package app.simple.core.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simple.core.runtime.CrashLog

/** 設定画面に置く「停止の記録」。記録があるときだけ中身とコピー・消去・安全モード解除を出す。 */
@Composable
fun CrashLogSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var text by remember { mutableStateOf(CrashLog.text(context)) }
    var safe by remember { mutableStateOf(CrashLog.safe(context)) }
    Section("停止の記録", modifier) {
        if (safe) {
            Note("安全モードです。起動時の付加的な処理を止めています。", color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { CrashLog.endSafe(context); safe = false }, Modifier.padding(horizontal = 8.dp)) {
                Text("安全モードを終える")
            }
        }
        if (text.isBlank()) {
            Note("記録はありません")
        } else {
            Text(
                text.take(4000),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Row(Modifier.padding(horizontal = 8.dp)) {
                TextButton(onClick = { copy(context, text) }) { Text("コピー") }
                TextButton(onClick = { CrashLog.clear(context); text = "" }) { Text("消去") }
            }
        }
    }
}

private fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("停止の記録", text))
}
