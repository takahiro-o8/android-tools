package app.simple.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val SectionOuterCorner = 20.dp
private val SectionInnerCorner = 6.dp

/** Segmented List 内の位置に応じた角丸（先頭の上角・末尾の下角だけ大きく丸める）。 */
internal fun segmentedItemShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(SectionOuterCorner)
    index == 0 -> RoundedCornerShape(
        topStart = SectionOuterCorner,
        topEnd = SectionOuterCorner,
        bottomStart = SectionInnerCorner,
        bottomEnd = SectionInnerCorner,
    )
    index == count - 1 -> RoundedCornerShape(
        topStart = SectionInnerCorner,
        topEnd = SectionInnerCorner,
        bottomStart = SectionOuterCorner,
        bottomEnd = SectionOuterCorner,
    )
    else -> RoundedCornerShape(SectionInnerCorner)
}

/**
 * 設定・詳細画面の共通枠（TopAppBar＋スクロール連動）。
 * スクロール領域がステータスバー・ナビゲーションバーと重ならないようにする。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                        }
                    }
                },
                actions = actions,
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = bottomBar,
        content = content,
    )
}

/** [SettingsSection] の中に 1 項目ずつ並べるためのスコープ。 */
class SettingsSectionScope internal constructor() {
    internal val entries = mutableListOf<@Composable () -> Unit>()

    /** 独立した 1 つの角丸カード行を追加する。 */
    fun item(content: @Composable () -> Unit) {
        entries += content
    }
}

/**
 * Pixel 設定画面標準の Segmented List セクション（見出し付き・Material 3 Expressive）。
 * `item { ... }` で並べた各項目を独立した角丸コンテナと 2dp の隙間で区切る。
 */
@Composable
fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    content: SettingsSectionScope.() -> Unit,
) {
    SettingsSectionImpl(title = title, modifier = modifier, content = content)
}

/** 見出しなしの Segmented List セクション。 */
@Composable
fun SettingsSection(
    modifier: Modifier = Modifier,
    content: SettingsSectionScope.() -> Unit,
) {
    SettingsSectionImpl(title = null, modifier = modifier, content = content)
}

@Composable
private fun SettingsSectionImpl(
    title: String?,
    modifier: Modifier,
    content: SettingsSectionScope.() -> Unit,
) {
    val entries = SettingsSectionScope().apply(content).entries
    if (entries.isEmpty()) return
    Column(modifier) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            entries.forEachIndexed { index, entry ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = segmentedItemShape(index, entries.size),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    entry()
                }
            }
        }
    }
}

/** 見出し付きのかたまり（単一カード版。既存画面との互換用。新規・刷新時は [SettingsSection] を使う）。 */
@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(SectionOuterCorner),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(vertical = 8.dp)) { content() }
        }
    }
}

/** Pixel と同じトグル（オンのときはテーマ色で塗り、つまみにチェック）。行全体のタップで切り替わる。 */
@Composable
fun SwitchRow(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    ListItem(
        supportingContent = description?.let { { Text(it) } },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                thumbContent = if (checked) ({ Icon(Icons.Filled.Check, contentDescription = null, Modifier.padding(2.dp)) }) else null,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .alpha(if (enabled) 1f else 0.38f),
    ) { Text(label) }
}

/** 複数選択できるチェックボックス行。行全体のタップで切り替わる。 */
@Composable
fun CheckboxRow(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    ListItem(
        supportingContent = description?.let { { Text(it) } },
        leadingContent = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .alpha(if (enabled) 1f else 0.38f),
    ) { Text(label) }
}

/** 別画面を開く・操作を実行する行（右端に矢印アイコン）。 */
@Composable
fun ActionRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    showArrow: Boolean = true,
) {
    ListItem(
        supportingContent = description?.let { { Text(it) } },
        trailingContent = if (showArrow) ({
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }) else null,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f),
    ) { Text(label) }
}

/**
 * 長めの単一選択や 4 択以上向けの選択行（Pixel 設定標準）。
 * 現在の選択値をサブテキストに表示し、タップでラジオボタン付きダイアログから選ぶ。
 */
@Composable
fun <T> SelectRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    val selectedIndex = options.indexOfFirst { it.first == selected }.takeIf { it >= 0 }
    val currentLabel = selectedIndex?.let { options[it].second } ?: ""
    val subtitle = when {
        description.isNullOrBlank() -> currentLabel
        currentLabel.isBlank() -> description
        else -> "$currentLabel（$description）"
    }
    ActionRow(
        label = label,
        description = subtitle.ifBlank { null },
        enabled = enabled,
        onClick = { open = true },
        modifier = modifier,
    )
    if (open) {
        ChoiceDialog(
            title = label,
            items = options.map { it.second },
            selected = selectedIndex ?: 0,
            onPick = { index ->
                open = false
                options.getOrNull(index)?.let { onSelect(it.first) }
            },
            onDismiss = { open = false },
        )
    }
}

/**
 * 段階・強さ・数値の選択（目盛りと現在値バッジ付きの Material 3 スライダー）。
 * 値が変わったタイミングで即座に [onSelect] を呼ぶ。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SliderRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    showEdgeLabels: Boolean = true,
    enabled: Boolean = true,
) {
    if (options.isEmpty()) return
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val currentLabel = options[selectedIndex].second
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .alpha(if (enabled) 1f else 0.38f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                if (!description.isNullOrBlank()) {
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    currentLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        if (options.size > 1) {
            val sliderState = remember(options.size) {
                SliderState(
                    selectedIndex.toFloat(),
                    (options.size - 2).coerceAtLeast(0),
                    0f..options.lastIndex.toFloat(),
                )
            }
            LaunchedEffect(selectedIndex) {
                if (sliderState.value.roundToInt() != selectedIndex) sliderState.value = selectedIndex.toFloat()
            }
            Slider(
                state = sliderState,
                onValueChange = { raw ->
                    sliderState.value = raw
                    val idx = raw.roundToInt().coerceIn(0, options.lastIndex)
                    if (idx != selectedIndex) onSelect(options[idx].first)
                },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
            if (showEdgeLabels) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        options.first().second,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (options.size >= 3 && options.size % 2 == 1) {
                        Text(
                            options[options.size / 2].second,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        options.last().second,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * 短い 2〜3 択の選択（Material 3 Expressive の Connected Button Group）。
 * チェックマークを差し込まず色と角丸の変化だけで選択を表し、高さを揃え、文字ズレを防ぐ。
 * 長めの文言や 4 択以上には [SelectRow] または [SliderRow] を使う。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ChoiceRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            options.forEachIndexed { index, (value, text) ->
                val isSelected = value == selected
                val shapes = when {
                    options.size == 1 -> ToggleButtonDefaults.shapesFor(44.dp)
                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
                androidx.compose.material3.FilledTonalToggleButton(
                    checked = isSelected,
                    onCheckedChange = { onSelect(value) },
                    shapes = shapes,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 44.dp)
                        .semantics { },
                ) {
                    Text(
                        text,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

/** 補足の小さな文字。`Note("文", 色)` と書ける。 */
@Suppress("ComposeModifierNotUsedAtRoot", "ModifierParameter")
@Composable
fun Note(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp))
}
