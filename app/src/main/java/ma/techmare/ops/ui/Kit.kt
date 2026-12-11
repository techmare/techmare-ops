package ma.techmare.ops.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------- text ----------
@Composable fun Body(t: String, modifier: Modifier = Modifier, style: TextStyle = T.body, color: Color = Color.Unspecified, maxLines: Int = Int.MAX_VALUE) =
    Text(t, modifier, style = style, color = if (color == Color.Unspecified) style.color else color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
@Composable fun Small(t: String, modifier: Modifier = Modifier, color: Color = C.annot) = Text(t, modifier, style = T.small, color = color)
@Composable fun MonoT(t: String, color: Color = C.annot, size: Int = 12, bold: Boolean = false, modifier: Modifier = Modifier) =
    Text(t, modifier, style = T.mono.copy(fontSize = size.sp, lineHeight = (size + 4).sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal), color = color)
@Composable fun Lead(t: String, modifier: Modifier = Modifier, size: Int = 30) =
    Text(t, modifier.padding(top = 14.dp, bottom = 2.dp).semantics { heading() }, style = T.lead.copy(fontSize = size.sp, lineHeight = (size + 2).sp))
@Composable fun Err(t: String) = Text(t, Modifier.padding(vertical = 4.dp).semantics { error(t) }, style = T.label, color = C.red)

/** Editorial section: 2 px carbon rule, mono caps title, optional meta on the right. */
@Composable
fun Sec(title: String, meta: String? = null, modifier: Modifier = Modifier, right: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(top = 24.dp, bottom = 6.dp)) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(C.carbon))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title.uppercase(), Modifier.weight(1f).semantics { heading() }, style = T.monoCaps)
            if (meta != null) MonoT(meta)
            right?.invoke()
        }
    }
}

// ---------- chips and tags ----------
enum class Tone { ac, ok, ba, wa, ne, ink }
@Composable
fun ChipT(t: String, tone: Tone = Tone.ne, modifier: Modifier = Modifier) {
    val fg = when (tone) {
        Tone.ac -> C.rust
        Tone.ok -> C.green
        Tone.ba -> C.red
        Tone.wa -> C.amber
        Tone.ne -> C.annot
        Tone.ink -> C.paper
    }
    val bg = if (tone == Tone.ink) C.carbon else Color.Transparent
    Box(modifier.background(bg).border(1.dp, if (tone == Tone.ink) bg else fg).padding(horizontal = 7.dp, vertical = 2.dp)) {
        Text(t, style = T.mono.copy(fontSize = 11.sp, lineHeight = 14.sp), color = fg, maxLines = 1)
    }
}
@Composable
fun Tag(t: String, color: Color = C.carbon) {
    Box(Modifier.drawBehind {
        drawRect(color, style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f))))
    }.padding(horizontal = 5.dp, vertical = 1.dp)) {
        Text(t, style = T.mono.copy(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp), color = color)
    }
}

// ---------- buttons ----------
enum class Kind { Primary, Secondary, Dark, Danger, Whats }
@Composable
fun Btn(
    t: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: Kind = Kind.Secondary, enabled: Boolean = true,
    small: Boolean = false, busy: Boolean = false, full: Boolean = false, desc: String? = null, trailing: (@Composable () -> Unit)? = null,
) {
    val (bg, fg, border) = when (kind) {
        Kind.Primary -> Triple(C.rust, C.onRust, C.rust)
        Kind.Secondary -> Triple(C.surface, C.carbon, C.carbon)
        Kind.Dark -> Triple(C.carbon, C.paper, C.carbon)
        Kind.Danger -> Triple(C.surface, C.red, C.red)
        Kind.Whats -> Triple(C.surface, C.wa, C.wa)
    }
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    Box(
        (if (full) modifier.fillMaxWidth() else modifier)
            .then(if (focused) Modifier.border(3.dp, C.carbon).padding(3.dp) else Modifier)
            .heightIn(min = if (small) 44.dp else 48.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .background(bg).border(2.dp, border)
            .clickable(enabled = enabled && !busy, interactionSource = src, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
            .then(if (desc != null) Modifier.semantics { contentDescription = desc } else Modifier)
            .padding(horizontal = if (small) 12.dp else 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(16.dp), color = fg, strokeWidth = 2.dp)
            Text(t, style = T.bold.copy(fontSize = if (small) 14.sp else 15.sp), color = fg, textAlign = TextAlign.Center)
            trailing?.invoke()
        }
    }
}
@Composable
fun LinkBtn(t: String, onClick: () -> Unit, color: Color = C.rust, modifier: Modifier = Modifier) {
    Box(modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
        Text(t, style = T.bold.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline), color = color)
    }
}

// ---------- fields ----------
@Composable
fun Field(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, hint: String? = null, placeholder: String = "",
    error: String? = null, number: Boolean = false, phone: Boolean = false, email: Boolean = false, password: Boolean = false,
    lines: Int = 1, enabled: Boolean = true, mono: Boolean = false,
) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    Column(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row { Text(label, style = T.label); if (hint != null) Text("  $hint", style = T.small) }
        Spacer(Modifier.height(6.dp))
        val border = when { error != null -> C.red; focused -> C.carbon; else -> C.annot }
        BasicTextField(
            value, onChange, enabled = enabled, interactionSource = src,
            textStyle = (if (mono) T.mono.copy(fontSize = 16.sp, color = C.carbon) else T.body.copy(fontSize = 16.sp)),
            singleLine = lines == 1, minLines = lines, cursorBrush = SolidColor(C.carbon),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = when { number -> KeyboardType.Number; phone -> KeyboardType.Phone; email -> KeyboardType.Email; password -> KeyboardType.Password; else -> KeyboardType.Text }),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .background(if (enabled) C.surface else C.mist)
                .border(if (error != null || focused) 2.dp else 1.dp, border)
                .semantics { contentDescription = label; if (error != null) error(error) },
            decorationBox = { inner ->
                Box(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = T.body.copy(fontSize = 16.sp), color = C.grey)
                    inner()
                }
            },
        )
        if (error != null) Err(error)
    }
}

/** A labelled select (opens a menu). */
@Composable
fun Select(label: String, options: Map<String, String>, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, error: String? = null) {
    var open by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, style = T.label)
        Spacer(Modifier.height(6.dp))
        Box {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).background(if (enabled) C.surface else C.mist).border(if (error != null) 2.dp else 1.dp, if (error != null) C.red else C.annot)
                    .clickable(enabled = enabled, role = Role.DropdownList) { open = true }.padding(horizontal = 12.dp)
                    .semantics { contentDescription = "$label : ${options[value] ?: value}" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(options[value] ?: value.ifBlank { "— choose —" }, Modifier.weight(1f), style = T.body.copy(fontSize = 16.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("▾", style = T.body)
            }
            DropdownMenu(open, { open = false }, Modifier.background(C.surface)) {
                options.forEach { (k, l) -> DropdownMenuItem(text = { Text(l, style = T.body) }, onClick = { open = false; onChange(k) }) }
            }
        }
        if (error != null) Err(error)
    }
}

@Composable
fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, sub: String? = null) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, null, colors = CheckboxDefaults.colors(checkedColor = C.rust, uncheckedColor = C.annot, checkmarkColor = C.onRust))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) { Body(label); if (sub != null) Small(sub) }
    }
}

@Composable
fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = C.rust
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).heightIn(min = 52.dp).background(C.surface).border(1.dp, C.carbon)
            .then(if (selected) Modifier.drawBehind { drawRect(accent, size = size.copy(width = 5.dp.toPx())) } else Modifier)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, null, colors = RadioButtonDefaults.colors(selectedColor = C.rust))
        Body(label, style = if (selected) T.bold else T.body)
    }
}

/** Horizontally scrolling filter buttons. */
@Composable
fun Seg(items: List<Triple<String, String, String?>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (k, l, n) ->
            val on = k == selected
            Box(
                Modifier.heightIn(min = 44.dp).background(if (on) C.carbon else Color.Transparent).border(1.dp, C.carbon)
                    .selectable(on, role = Role.Tab) { onSelect(k) }.padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(l, style = T.body.copy(fontSize = 14.sp), color = if (on) C.paper else C.carbon)
                    if (n != null) Text(n, style = T.mono, color = if (on) C.paper else C.annot)
                }
            }
        }
    }
}

// ---------- blocks ----------
@Composable
fun Banner(t: String, tone: Tone = Tone.ne, modifier: Modifier = Modifier, content: (@Composable ColumnScope.() -> Unit)? = null) {
    val (fg, bg) = when (tone) { Tone.ba -> C.red to C.redBg; Tone.wa -> C.warningText to C.amberBg; Tone.ok -> C.green to C.okBg; Tone.ac -> C.rust to C.surface; else -> C.carbon to C.mist }
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp).background(bg).border(1.dp, if (tone == Tone.ne) C.mist else fg).padding(12.dp)) {
        Text(t, style = T.body.copy(fontSize = 14.sp), color = fg)
        content?.invoke(this)
    }
}
@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().padding(vertical = 6.dp).background(C.surface).border(1.dp, C.carbon).padding(14.dp), content = content)

@Composable
fun Empty(t: String, modifier: Modifier = Modifier) {
    val border = C.grey
    Box(modifier.fillMaxWidth().padding(vertical = 14.dp).drawBehind {
        drawRect(border, style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))))
    }.padding(horizontal = 14.dp, vertical = 26.dp), contentAlignment = Alignment.Center) {
        Text(t, style = T.body.copy(fontSize = 14.sp), color = C.annot, textAlign = TextAlign.Center)
    }
}

@Composable
fun Skeleton(rows: Int = 5) {
    val tr = rememberInfiniteTransition(label = "sk")
    val a by tr.animateFloat(0.55f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).semantics { contentDescription = "Loading" }) {
        repeat(rows) { Box(Modifier.fillMaxWidth().padding(vertical = 5.dp).height(62.dp).alpha(a).background(C.mist)) }
        MonoT("Loading…")
    }
}

/** A list row: one touch target, 1 px rule below. */
@Composable
fun ListRow(onClick: (() -> Unit)? = null, modifier: Modifier = Modifier, selected: Boolean = false, minH: Dp = 64.dp, desc: String? = null, content: @Composable RowScope.() -> Unit) {
    val accent = C.rust
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = minH)
                .then(if (selected) Modifier.background(C.surface).drawBehind { drawRect(accent, size = size.copy(width = 4.dp.toPx())) } else Modifier)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .then(if (desc != null) Modifier.semantics(mergeDescendants = true) { contentDescription = desc } else Modifier)
                .padding(horizontal = 6.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp), content = content,
        )
        HorizontalDivider(color = C.rule, thickness = 1.dp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Flow(modifier: Modifier = Modifier, gap: Dp = 8.dp, content: @Composable () -> Unit) =
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) { content() }

@Composable
fun KV(k: String, v: String, modifier: Modifier = Modifier, vStyle: TextStyle = T.num) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Body(k, Modifier.weight(1f), style = T.body.copy(fontSize = 14.sp)); Text(v, style = vStyle)
    }
    HorizontalDivider(color = C.rule)
}

/** KPI grid cell. */
@Composable
fun Kpi(label: String, value: String, sub: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.background(C.surface).border(0.5.dp, C.carbon).padding(10.dp)) {
        MonoT(label); Text(value, style = T.num.copy(fontSize = 19.sp)); if (sub != null) Small(sub)
    }
}

/** Four inspection results as real radio segments. */
@Composable
fun ResultSeg(value: String, onPick: (String) -> Unit, name: String) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ma.techmare.ops.data.Fr.RESULTS.forEach { (k, l) ->
            val on = value == k
            val bg = if (!on) C.surface else when (k) { "ok" -> C.green; "defect" -> C.red; "nt" -> C.amber; else -> C.annot }
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).background(bg).border(1.dp, C.carbon)
                    .selectable(on, role = Role.RadioButton) { onPick(k) }.semantics { contentDescription = "$name : $l" },
                contentAlignment = Alignment.Center,
            ) { Text(l, style = T.body.copy(fontSize = 13.sp), color = if (on) C.onStatus else C.carbon) }
        }
    }
}

val Pad = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp)
val ZeroShape = RoundedCornerShape(0.dp)

/** Compact search box: icon, no separate label (the hint says what it searches), clear button. */
@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, desc: String = "Search") {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    BasicTextField(
        value, onChange, interactionSource = src, singleLine = true, textStyle = T.body.copy(fontSize = 16.sp), cursorBrush = SolidColor(C.carbon),
        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 48.dp).background(C.surface)
            .border(if (focused) 2.dp else 1.dp, if (focused) C.carbon else C.annot).semantics { contentDescription = desc },
        decorationBox = { inner ->
            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icn(Ic.search, null, C.annot, 18.dp)
                Box(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 12.dp)) {
                    if (value.isEmpty()) Text(placeholder, style = T.body.copy(fontSize = 16.sp), color = C.grey, maxLines = 1)
                    inner()
                }
                if (value.isNotEmpty()) Box(Modifier.size(48.dp).clickable(role = Role.Button) { onChange("") }.semantics { contentDescription = "Clear" }, contentAlignment = Alignment.Center) { Icn(Ic.close, null, size = 18.dp) }
            }
        },
    )
}

/** A date (yyyy-MM-dd) chosen with the calendar instead of typed. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, clearable: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, style = T.label)
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).background(C.surface).border(1.dp, C.annot)
                .clickable(role = Role.Button) { open = true }.semantics { contentDescription = "$label : ${value.ifBlank { "none" }}" }.padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (value.isBlank()) "Choose a date" else ma.techmare.ops.data.Fr.dateLabel(value), Modifier.weight(1f), style = T.body.copy(fontSize = 16.sp), color = if (value.isBlank()) C.grey else C.carbon)
            if (clearable && value.isNotBlank()) Box(Modifier.size(48.dp).clickable(role = Role.Button) { onChange("") }.semantics { contentDescription = "Clear the date" }, contentAlignment = Alignment.Center) { Icn(Ic.close, null, size = 18.dp) }
            else Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icn(Ic.today, null, size = 18.dp) }
        }
    }
    if (open) {
        val init = runCatching { java.time.LocalDate.parse(value).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull() ?: System.currentTimeMillis()
        val st = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = init)
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = { LinkBtn("OK", { st.selectedDateMillis?.let { onChange(java.time.Instant.ofEpochMilli(it).atOffset(java.time.ZoneOffset.UTC).toLocalDate().toString()) }; open = false }) },
            dismissButton = { LinkBtn("Cancel", { open = false }, C.annot) },
        ) { androidx.compose.material3.DatePicker(st, showModeToggle = false) }
    }
}

/** Fixed action bar at the bottom of a screen: the main action stays under the thumb. */
@Composable
fun ActionBar(content: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(C.paper)) {
        HorizontalDivider(color = C.carbon, thickness = 1.dp)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}
