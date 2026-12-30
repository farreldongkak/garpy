package com.garp.tracker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun ShadowBox(
    modifier: Modifier = Modifier,
    bg: Color,
    border: Color = Color.Unspecified,
    shadow: Color = Color.Unspecified,
    offset: Dp = 3.dp,
    radius: Dp = 5.dp,
    borderWidth: Dp = 1.5.dp,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Box(modifier) {
        if (offset > 0.dp) {
            Box(Modifier.matchParentSize().padding(start = offset, top = offset).background(shadow, shape))
        }
        var contentModifier = Modifier
            .padding(end = offset, bottom = offset)
            .background(bg, shape)
        if (borderWidth > 0.dp && border != Color.Unspecified) {
            contentModifier = contentModifier.border(borderWidth, border, shape)
        }
        if (onClick != null) {
            contentModifier = contentModifier.clickable(enabled = enabled, onClick = onClick)
        }
        Box(contentModifier.padding(contentPadding), contentAlignment = contentAlignment, content = content)
    }
}

@Composable
fun GarpButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    danger: Boolean = false,
    ghost: Boolean = false,
    small: Boolean = false,
    enabled: Boolean = true,
    trailing: String? = null,
) {
    val c = LocalGarpColors.current
    val bg = when {
        danger -> c.red
        primary -> c.ink
        ghost -> Color.Transparent
        else -> c.card
    }
    val fg = when {
        danger -> c.onRed
        primary -> c.paper
        ghost -> c.ink2
        else -> c.ink
    }
    val borderColor = if (ghost) Color.Transparent else c.ink
    val shadowColor = when {
        ghost -> Color.Transparent
        danger -> c.ink
        primary -> c.green
        else -> c.ink
    }
    val shadowOffset = if (ghost) 0.dp else if (small) 2.dp else 3.dp
    ShadowBox(
        modifier = modifier.alpha(if (enabled) 1f else 0.5f),
        bg = bg,
        border = borderColor,
        shadow = shadowColor,
        offset = shadowOffset,
        radius = 5.dp,
        borderWidth = if (ghost) 0.dp else 1.5.dp,
        onClick = if (enabled) onClick else null,
        enabled = enabled,
        contentPadding = PaddingValues(
            horizontal = if (small) 9.dp else 14.dp,
            vertical = if (small) 5.dp else 8.dp,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = text,
                color = fg,
                fontFamily = GarpDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = if (small) 11.sp else 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailing != null) {
                Spacer(Modifier.width(5.dp))
                Text(
                    text = trailing,
                    color = if (primary && !danger) c.onInkAccent else fg,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (small) 12.sp else 14.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun IconSquareButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalGarpColors.current
    ShadowBox(
        modifier = modifier.size(34.dp),
        bg = c.card,
        border = c.ink,
        shadow = c.ink,
        offset = 2.dp,
        radius = 5.dp,
        contentPadding = PaddingValues(0.dp),
        onClick = onClick,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = c.ink, modifier = Modifier.size(16.dp))
    }
}

@Composable
fun ThemeToggleButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalGarpColors.current
    ShadowBox(
        modifier = modifier.size(34.dp),
        bg = c.card,
        border = c.ink,
        shadow = c.ink,
        offset = 2.dp,
        radius = 5.dp,
        contentPadding = PaddingValues(0.dp),
        onClick = onClick,
    ) {
        Canvas(Modifier.size(16.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val ink = c.ink
            if (c.dark) {
                drawCircle(color = ink, radius = 3.4.dp.toPx(), center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx()))
                for (i in 0 until 8) {
                    val angle = Math.toRadians((i * 45).toDouble())
                    val r1 = 5.8.dp.toPx()
                    val r2 = 7.4.dp.toPx()
                    drawLine(
                        color = ink,
                        start = Offset(cx + kotlin.math.cos(angle).toFloat() * r1, cy + kotlin.math.sin(angle).toFloat() * r1),
                        end = Offset(cx + kotlin.math.cos(angle).toFloat() * r2, cy + kotlin.math.sin(angle).toFloat() * r2),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            } else {
                drawCircle(color = ink, radius = 6.2.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = c.card, radius = 5.2.dp.toPx(), center = Offset(cx + 3.4.dp.toPx(), cy - 2.6.dp.toPx()))
            }
        }
    }
}

@Composable
fun Kicker(text: String, modifier: Modifier = Modifier, color: Color? = null) {
    val c = LocalGarpColors.current
    Text(
        text = text.uppercase(),
        color = color ?: c.ink3,
        fontFamily = GarpMono,
        fontSize = 9.5.sp,
        letterSpacing = 1.4.sp,
        modifier = modifier,
    )
}

@Composable
fun StatusStamp(status: String, modifier: Modifier = Modifier) {
    val c = LocalGarpColors.current
    val fg = when (status) {
        "ontheway" -> c.green
        "allocated" -> c.blue
        "prepare" -> c.amber
        "cancelled", "expired" -> c.red
        else -> c.ink3
    }
    val bg = when (status) {
        "ontheway" -> c.greenSoft
        "allocated" -> c.blueSoft
        "prepare" -> c.amberSoft
        "cancelled", "expired" -> c.redSoft
        else -> Color.Transparent
    }
    Box(
        modifier = modifier
            .rotate(-1.5f)
            .background(bg, RoundedCornerShape(3.dp))
            .border(1.5.dp, fg, RoundedCornerShape(3.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = statusLabel(status).uppercase(),
            color = fg,
            fontFamily = GarpMono,
            fontWeight = FontWeight.Medium,
            fontSize = 8.5.sp,
            letterSpacing = 0.6.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun DashedLine(color: Color, modifier: Modifier = Modifier, strokeWidth: Dp = 1.5.dp, dash: Dp = 6.dp, gap: Dp = 4.dp) {
    Canvas(modifier.fillMaxWidth().height(strokeWidth)) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = strokeWidth.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx()), 0f),
        )
    }
}

@Composable
fun DottedLeader(modifier: Modifier = Modifier, color: Color? = null) {
    val c = LocalGarpColors.current
    Canvas(modifier.height(1.5.dp)) {
        drawLine(
            color = color ?: c.line2,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.4.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.2.dp.toPx(), 3.dp.toPx()), 0f),
        )
    }
}

@Composable
fun LedgerRow(label: String, value: String, modifier: Modifier = Modifier) {
    val c = LocalGarpColors.current
    Row(modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.ink2, fontFamily = GarpDisplay, fontSize = 12.5.sp)
        DottedLeader(Modifier.weight(1f).padding(horizontal = 8.dp))
        Text(value, color = c.ink, fontFamily = GarpMono, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, maxLines = 1)
    }
}

@Composable
fun GarpInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = false,
    minHeight: Dp = 0.dp,
    mono: Boolean = true,
    fontSize: TextUnit = 12.sp,
    onImeDone: (() -> Unit)? = null,
) {
    val c = LocalGarpColors.current
    val shape = RoundedCornerShape(5.dp)
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        singleLine = singleLine,
        textStyle = TextStyle(
            color = c.ink,
            fontFamily = if (mono) GarpMono else GarpDisplay,
            fontSize = fontSize,
            lineHeight = fontSize * 1.55f,
        ),
        cursorBrush = SolidColor(c.green),
        keyboardOptions = if (singleLine) KeyboardOptions(imeAction = ImeAction.Done) else KeyboardOptions.Default,
        keyboardActions = KeyboardActions(onDone = { onImeDone?.invoke() }),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .then(if (minHeight > 0.dp) Modifier.heightIn(min = minHeight) else Modifier)
                    .background(if (focused) c.card else c.paper2, shape)
                    .border(if (focused) 2.dp else 1.5.dp, if (focused) c.green else c.ink, shape)
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = c.ink3,
                        fontFamily = GarpMono,
                        fontSize = fontSize,
                        lineHeight = fontSize * 1.55f,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
fun BrandStamp(size: Dp = 30.dp) {
    val c = LocalGarpColors.current
    Box(Modifier.size(size + 2.dp)) {
        Box(Modifier.matchParentSize().padding(start = 2.dp, top = 2.dp).background(c.green, RoundedCornerShape(5.dp)))
        Box(Modifier.size(size).background(c.ink, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
            Text(
                text = "G",
                color = c.paper,
                fontFamily = GarpDisplay,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.6f).sp,
                lineHeight = (size.value * 0.6f).sp,
            )
        }
    }
}

@Composable
fun GarpTopBar(store: GarpStore) {
    val c = LocalGarpColors.current
    var clock by remember { mutableStateOf(GarpFormat.wibClockNow()) }
    LaunchedEffect(Unit) {
        while (true) {
            clock = GarpFormat.wibClockNow()
            delay(1000)
        }
    }
    val connColor = when (store.connection) {
        ConnState.CONNECTED -> c.green
        ConnState.OFFLINE -> c.red
        ConnState.CONNECTING -> c.amber
    }
    val connLabel = when (store.connection) {
        ConnState.CONNECTED -> "LIVE"
        ConnState.OFFLINE -> "OFFLINE"
        ConnState.CONNECTING -> "MENYAMBUNG"
    }
    Column(Modifier.fillMaxWidth().background(c.paper)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { store.page = GarpPage.MAP },
            ) {
                BrandStamp(30.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "GARP",
                    color = c.ink,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    letterSpacing = (-0.4).sp,
                )
            }
            Spacer(Modifier.width(9.dp))
            Row(
                modifier = Modifier
                    .background(Color.Transparent, RoundedCornerShape(3.dp))
                    .border(1.5.dp, if (store.connection == ConnState.CONNECTED) c.ink else c.line2, RoundedCornerShape(3.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).background(connColor, CircleShape))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = connLabel,
                    color = if (store.connection == ConnState.CONNECTED) c.ink else c.ink3,
                    fontFamily = GarpMono,
                    fontSize = 8.sp,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(clock, color = c.ink, fontFamily = GarpMono, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                Text("WIB", color = c.ink3, fontFamily = GarpMono, fontSize = 7.sp, letterSpacing = 1.2.sp)
            }
            Spacer(Modifier.width(8.dp))
            IconSquareButton(Icons.Filled.Settings, "Pengaturan server", { store.showSettings = true })
            Spacer(Modifier.width(6.dp))
            ThemeToggleButton(onClick = { store.toggleTheme() })
        }
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(c.ink))
    }
}

@Composable
fun GarpBottomBar(store: GarpStore) {
    val c = LocalGarpColors.current
    val shape = RoundedCornerShape(5.dp)
    Column(Modifier.fillMaxWidth().background(c.paper)) {
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(c.ink))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            GarpPage.values().forEach { p ->
                val active = store.page == p
                Box(Modifier.weight(1f).height(48.dp)) {
                    if (active) {
                        Box(Modifier.matchParentSize().padding(start = 2.dp, top = 2.dp).background(c.green, shape))
                    }
                    Box(
                        modifier = Modifier
                            .padding(end = if (active) 2.dp else 0.dp, bottom = if (active) 2.dp else 0.dp)
                            .fillMaxWidth()
                            .height(if (active) 46.dp else 48.dp)
                            .background(if (active) c.ink else Color.Transparent, shape)
                            .clickable { store.page = p },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = p.idx,
                                color = if (active) c.paper.copy(alpha = 0.65f) else c.ink3,
                                fontFamily = GarpMono,
                                fontSize = 7.5.sp,
                                letterSpacing = 0.6.sp,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = p.label,
                                color = if (active) c.paper else c.ink3,
                                fontFamily = GarpDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                            )
                        }
                        if (p == GarpPage.MAP) {
                            val count = store.activeOrders.size
                            if (count > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 3.dp, end = 8.dp)
                                        .size(16.dp)
                                        .background(c.green, CircleShape)
                                        .border(1.5.dp, c.ink, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(count.toString(), color = c.paper, fontFamily = GarpMono, fontWeight = FontWeight.Medium, fontSize = 8.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ToastOverlay(store: GarpStore, modifier: Modifier = Modifier) {
    val c = LocalGarpColors.current
    val toast = store.toast ?: return
    LaunchedEffect(toast.id) {
        delay(3200)
        store.clearToast(toast.id)
    }
    Box(modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 14.dp), contentAlignment = Alignment.BottomCenter) {
        ShadowBox(
            bg = c.ink,
            border = c.ink,
            shadow = if (toast.error) c.red else c.green,
            offset = 3.dp,
            radius = 5.dp,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (toast.error) "✕" else "●",
                    color = if (toast.error) c.red else c.onInkAccent,
                    fontFamily = GarpMono,
                    fontSize = 9.sp,
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = toast.text,
                    color = c.paper,
                    fontFamily = GarpMono,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                )
            }
        }
    }
}

@Composable
fun ConfirmDialog(store: GarpStore) {
    val req = store.confirm ?: return
    val c = LocalGarpColors.current
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { store.dismissConfirm() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 26.dp), contentAlignment = Alignment.Center) {
            ShadowBox(
                modifier = Modifier.fillMaxWidth(),
                bg = c.card,
                border = c.ink,
                shadow = c.ink,
                offset = 5.dp,
                radius = 8.dp,
                contentPadding = PaddingValues(20.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Kicker("KONFIRMASI", color = c.red)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = req.title,
                        color = c.ink,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        lineHeight = 24.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = req.body,
                        color = c.ink2,
                        fontFamily = GarpDisplay,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        GarpButton("Batal", { store.dismissConfirm() }, primary = false)
                        Spacer(Modifier.width(8.dp))
                        GarpButton(req.okLabel, { store.confirmDelete() }, danger = true)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(store: GarpStore) {
    if (!store.showSettings) return
    val c = LocalGarpColors.current
    var draft by remember { mutableStateOf(store.serverUrl.ifBlank { "" }) }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { if (store.serverUrl.isNotBlank()) store.showSettings = false },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
            ShadowBox(
                modifier = Modifier.fillMaxWidth(),
                bg = c.card,
                border = c.ink,
                shadow = c.ink,
                offset = 5.dp,
                radius = 8.dp,
                contentPadding = PaddingValues(20.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Kicker("PENGATURAN")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Alamat Server GARP",
                        color = c.ink,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 21.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Masukkan URL server GARP kamu, misalnya https://track.domainkamu.com atau http://192.168.1.10:3000.",
                        color = c.ink2,
                        fontFamily = GarpDisplay,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    GarpInput(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "https://track.domainkamu.com",
                        singleLine = true,
                        onImeDone = { if (draft.isNotBlank()) store.updateServerUrl(draft) },
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        if (store.serverUrl.isNotBlank()) {
                            GarpButton("Batal", { store.showSettings = false }, primary = false)
                            Spacer(Modifier.width(8.dp))
                        }
                        GarpButton("Simpan & Buka", { store.updateServerUrl(draft) }, enabled = draft.isNotBlank())
                    }
                }
            }
        }
    }
}

@Composable
fun ServerSetupScreen(store: GarpStore) {
    val c = LocalGarpColors.current
    var draft by remember { mutableStateOf("") }
    Box(
        modifier = Modifier.fillMaxSize().background(c.paper).padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandStamp(34.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "GARP",
                    color = c.ink,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    letterSpacing = (-0.5).sp,
                )
            }
            Spacer(Modifier.height(18.dp))
            ShadowBox(
                modifier = Modifier.fillMaxWidth(),
                bg = c.card,
                border = c.ink,
                shadow = c.ink,
                offset = 5.dp,
                radius = 8.dp,
                contentPadding = PaddingValues(22.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Kicker("HUBUNGKAN")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Hubungkan ke Server GARP",
                        color = c.ink,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        lineHeight = 26.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Masukkan alamat server GARP kamu (contoh: https://track.domainkamu.com atau http://192.168.1.10:3000).",
                        color = c.ink2,
                        fontFamily = GarpDisplay,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    GarpInput(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "https://track.domainkamu.com",
                        singleLine = true,
                        onImeDone = { if (draft.isNotBlank()) store.updateServerUrl(draft) },
                    )
                    Spacer(Modifier.height(16.dp))
                    GarpButton(
                        text = "Simpan & Buka",
                        onClick = { store.updateServerUrl(draft) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = draft.isNotBlank(),
                        trailing = "→",
                    )
                }
            }
        }
    }
}
