package app.simple.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

// 全アプリ共通のダイアログ（Material 3 の AlertDialog）。ボタンを押しても自動では閉じない：閉じるのは呼び出し側。

/** お知らせ（OKだけ）。長い文はスクロールする。 */
@Composable
fun MessageDialog(text: String, onDismiss: () -> Unit, title: String? = null, confirm: String = "OK") {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = title?.let { { Text(it) } },
        text = { Text(text, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(confirm) } },
    )
}

/** 確認（キャンセル・実行。[neutral] で3つ目のボタン）。 */
@Composable
fun ConfirmDialog(
    title: String?,
    text: String?,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismiss: String = "キャンセル",
    neutral: Pair<String, () -> Unit>? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = title?.let { { Text(it) } },
        text = text?.let { { Text(it, Modifier.verticalScroll(rememberScrollState())) } },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = {
            Row {
                neutral?.let { (label, action) -> TextButton(onClick = action) { Text(label) } }
                TextButton(onClick = onDismiss) { Text(dismiss) }
            }
        },
    )
}

/**
 * 文字の入力。開くと入力欄にフォーカスし、[selection] の範囲を選んだ状態にする（名前の変更で拡張子を除くなど）。
 * [validate] が文字列を返したら、それを誤りとして表示して閉じない。[error] は呼び出し側からの誤り表示。
 * [password] は伏せ字の欄（閉じたら入力を消す）。
 */
@Composable
fun TextInputDialog(
    title: String,
    initial: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    selection: TextRange = TextRange(0, initial.length),
    label: String? = null,
    numeric: Boolean = false,
    multiLine: Boolean = false,
    password: Boolean = false,
    confirm: String = "OK",
    error: String? = null,
    validate: (String) -> String? = { null },
) {
    val state = rememberTextFieldState(initial, selection)
    var invalid by remember { mutableStateOf<String?>(null) }
    val shown = invalid ?: error
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    if (password) DisposableEffect(state) { onDispose { state.clearText() } }
    val field = Modifier.fillMaxWidth().focusRequester(focus)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (password) {
                OutlinedSecureTextField(
                    state = state,
                    label = label?.let { { Text(it) } },
                    isError = shown != null,
                    supportingText = shown?.let { { Text(it) } },
                    modifier = field,
                )
            } else {
                OutlinedTextField(
                    state = state,
                    label = label?.let { { Text(it) } },
                    lineLimits = if (multiLine) TextFieldLineLimits.MultiLine(minHeightInLines = 3) else TextFieldLineLimits.SingleLine,
                    isError = shown != null,
                    supportingText = shown?.let { { Text(it) } },
                    keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
                    modifier = field,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = state.text.toString()
                invalid = validate(value)
                if (invalid == null) onConfirm(value)
            }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}

/** 一覧から1つ選ぶ。[selected] があれば丸印で今の値を示し、その近くから表示する。 */
@Composable
fun ChoiceDialog(
    title: String?,
    items: List<String>,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
    selected: Int? = null,
    dismiss: String = "キャンセル",
) {
    val list = rememberLazyListState(initialFirstVisibleItemIndex = ((selected ?: 0) - 2).coerceAtLeast(0))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = title?.let { { Text(it) } },
        text = {
            LazyColumn(state = list, modifier = Modifier.heightIn(max = 480.dp)) {
                itemsIndexed(items) { index, label ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = if (selected != null) Role.RadioButton else Role.Button) { onPick(index) }
                            .padding(horizontal = 4.dp),
                    ) {
                        if (selected != null) RadioButton(selected = index == selected, onClick = null)
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = if (selected != null) 12.dp else 0.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss) } },
    )
}

/** 進み具合（[fraction] が無ければ動き続ける帯）。戻る操作・外側のタップでは閉じない。[onCancel] で中止ボタン。 */
@Composable
fun ProgressDialog(title: String, status: String? = null, fraction: Float? = null, onCancel: (() -> Unit)? = null, cancel: String = "中止") {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                status?.let { Text(it) }
                if (fraction == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {},
        dismissButton = onCancel?.let { { TextButton(onClick = it) { Text(cancel) } } },
    )
}
