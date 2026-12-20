package app.simple.core.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simple.core.runtime.CrashLog

/** 設定画面に置く「停止の記録」。基本は折りたたんで表示し、見出しのタップで開閉する。安全モードの警告と解除だけは常に出す。 */
@Composable
fun CrashLogSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var text by remember { mutableStateOf(CrashLog.text(context)) }
    var safe by remember { mutableStateOf(CrashLog.safe(context)) }
    var expanded by remember { mutableStateOf(false) }
    val showBody = safe || expanded
    val itemCount = if (showBody) 2 else 1

    Column(modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = segmentedItemShape(0, itemCount),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "停止の記録",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                if (text.isNotBlank() && !expanded) {
                    Text(
                        "記録あり",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "折りたたむ" else "展開する",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (showBody) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = segmentedItemShape(1, itemCount),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    if (safe) {
                        Note("安全モードです。起動時の付加的な処理を止めています。", MaterialTheme.colorScheme.error)
                        TextButton(onClick = { CrashLog.endSafe(context); safe = false }, Modifier.padding(horizontal = 8.dp)) {
                            Text("安全モードを終える")
                        }
                    }
                    if (expanded) {
                        if (text.isBlank()) {
                            Note("記録はありません")
                        } else {
                            Row(Modifier.padding(horizontal = 8.dp)) {
                                TextButton(onClick = { copy(context, text) }) { Text("コピー") }
                                TextButton(onClick = { CrashLog.clear(context); text = "" }) { Text("消去") }
                            }
                            Text(
                                text.take(4000),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("停止の記録", text))
}
