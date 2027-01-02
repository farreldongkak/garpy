package com.garp.tracker

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
fun SurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    padding: PaddingValues = PaddingValues(0.dp),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalGarpColors.current
    Column(
        modifier = modifier
            .shadow(8.dp, shape, clip = false)
            .background(c.surface, shape)
            .border(1.dp, c.border, shape)
            .clip(shape)
            .padding(padding),
        horizontalAlignment = horizontalAlignment,
        content = content,
    )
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
    val shape = RoundedCornerShape(if (small) 10.dp else 14.dp)
    val bg = when {
        danger -> c.coral
        primary -> c.green
        ghost -> Color.Transparent
        else -> c.surface
    }
    val fg = when {
        danger -> Color.White
        primary -> c.onGreen
        ghost -> c.muted
        else -> c.ink
    }
    val borderColor = when {
        ghost -> Color.Transparent
        primary -> c.green
        danger -> c.coral
        else -> c.border
    }
    val shadowMod = if (ghost || !enabled) Modifier else Modifier.shadow(
        elevation = if (primary || danger) 6.dp else 2.dp,
        shape = shape,
        clip = false,
        ambientColor = (if (primary) c.green else Color.Black).copy(alpha = 0.25f),
        spotColor = (if (primary) c.green else Color.Black).copy(alpha = 0.35f),
    )
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .then(shadowMod)
            .background(bg, shape)
            .border(1.dp, borderColor, shape)
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
            .height(if (small) 36.dp else 48.dp)
            .padding(horizontal = if (small) 12.dp else 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = text,
                color = fg,
                fontFamily = GarpDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = if (small) 12.5.sp else 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailing != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = trailing,
                    color = fg,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (small) 12.5.sp else 14.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 19.dp,
) {
    val c = LocalGarpColors.current
    Box(
        modifier = modifier
            .size(size)
            .shadow(6.dp, CircleShape, clip = false)
            .background(c.surface, CircleShape)
            .border(1.dp, c.border, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = c.ink, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun ThemeToggleButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalGarpColors.current
    Box(
        modifier = modifier
            .size(40.dp)
            .shadow(6.dp, CircleShape, clip = false)
            .background(c.surface, CircleShape)
            .border(1.dp, c.border, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(19.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val ink = c.ink
            if (c.dark) {
                drawCircle(color = ink, radius = 6.6.dp.toPx(), center = Offset(cx + 1.6.dp.toPx(), cy))
                drawCircle(color = c.surface, radius = 5.8.dp.toPx(), center = Offset(cx + 4.4.dp.toPx(), cy - 2.4.dp.toPx()))
            } else {
                drawCircle(color = ink, radius = 3.4.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 1.7.dp.toPx()))
                for (i in 0 until 8) {
                    val angle = Math.toRadians((i * 45).toDouble())
                    val r1 = 5.8.dp.toPx()
                    val r2 = 7.6.dp.toPx()
                    drawLine(
                        color = ink,
                        start = Offset(cx + kotlin.math.cos(angle).toFloat() * r1, cy + kotlin.math.sin(angle).toFloat() * r1),
                        end = Offset(cx + kotlin.math.cos(angle).toFloat() * r2, cy + kotlin.math.sin(angle).toFloat() * r2),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

@Composable
fun StatusPill(status: String, text: String? = null, modifier: Modifier = Modifier) {
    val c = LocalGarpColors.current
    val fg = when (status) {
        "ontheway" -> c.greenDark
        "allocated" -> c.orangeInk
        "prepare" -> c.blue
        "cancelled", "expired" -> c.coralInk
        else -> c.slate
    }
    val bg = when (status) {
        "ontheway" -> c.greenTint
        "allocated" -> c.orangeTint
        "prepare" -> c.blueTint
        "cancelled", "expired" -> c.coralTint
        else -> c.surface2
    }
    Row(
        modifier = modifier
            .background(bg, RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(fg.copy(alpha = 0.85f), CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(
            text = text ?: statusLabel(status),
            color = fg,
            fontFamily = GarpDisplay,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            maxLines = 1,
        )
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
    mono: Boolean = false,
    filled: Boolean = true,
    bordered: Boolean = true,
    fontSize: TextUnit = 13.sp,
    onImeDone: (() -> Unit)? = null,
) {
    val c = LocalGarpColors.current
    val shape = RoundedCornerShape(12.dp)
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
            lineHeight = fontSize * 1.5f,
        ),
        cursorBrush = SolidColor(c.green),
        keyboardOptions = if (singleLine) KeyboardOptions(imeAction = ImeAction.Done) else KeyboardOptions.Default,
        keyboardActions = KeyboardActions(onDone = { onImeDone?.invoke() }),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .then(if (minHeight > 0.dp) Modifier.heightIn(min = minHeight) else Modifier)
                    .background(if (!bordered) Color.Transparent else if (focused || !filled) c.surface else c.surface2, shape)
                    .then(if (bordered) Modifier.border(if (focused) 1.5.dp else 1.dp, if (focused) c.green else c.border, shape) else Modifier)
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = c.faint,
                        fontFamily = GarpDisplay,
                        fontSize = fontSize,
                        lineHeight = fontSize * 1.5f,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
fun BrandMark(size: Dp = 10.dp) {
    val c = LocalGarpColors.current
    Box(Modifier.size(size).background(c.green, RoundedCornerShape(size * 0.3f)))
}

@Composable
fun ScooterGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = (w * 0.09f).coerceAtLeast(1.5.dp.toPx())
        val wheelR = w * 0.13f
        drawCircle(color = color, radius = wheelR, center = Offset(w * 0.22f, h * 0.76f), style = Stroke(width = sw))
        drawCircle(color = color, radius = wheelR, center = Offset(w * 0.78f, h * 0.76f), style = Stroke(width = sw))
        drawLine(color, Offset(w * 0.34f, h * 0.76f), Offset(w * 0.56f, h * 0.76f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.56f, h * 0.76f), Offset(w * 0.68f, h * 0.36f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.68f, h * 0.36f), Offset(w * 0.5f, h * 0.36f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.5f, h * 0.36f), Offset(w * 0.42f, h * 0.56f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.42f, h * 0.56f), Offset(w * 0.3f, h * 0.56f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.62f, h * 0.25f), Offset(w * 0.76f, h * 0.25f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.76f, h * 0.25f), Offset(w * 0.83f, h * 0.52f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun ExpandGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()
        drawLine(color, Offset(w * 0.86f, h * 0.14f), Offset(w * 0.5f, h * 0.5f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.14f, h * 0.86f), Offset(w * 0.5f, h * 0.5f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.62f, h * 0.14f), Offset(w * 0.86f, h * 0.14f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.86f, h * 0.14f), Offset(w * 0.86f, h * 0.38f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.86f), Offset(w * 0.14f, h * 0.86f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.14f, h * 0.86f), Offset(w * 0.14f, h * 0.62f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
private fun NavGlyph(page: GarpPage, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = 1.9.dp.toPx()
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(color, Offset(w * x1, h * y1), Offset(w * x2, h * y2), strokeWidth = sw, cap = StrokeCap.Round)
        }
        when (page) {
            GarpPage.MAP -> {
                val pts = listOf(
                    0.12f to 0.24f, 0.38f to 0.14f, 0.62f to 0.24f, 0.88f to 0.14f,
                    0.88f to 0.76f, 0.62f to 0.86f, 0.38f to 0.76f, 0.12f to 0.86f,
                )
                for (i in pts.indices) {
                    val a = pts[i]
                    val b = pts[(i + 1) % pts.size]
                    line(a.first, a.second, b.first, b.second)
                }
                line(0.38f, 0.14f, 0.38f, 0.76f)
                line(0.62f, 0.24f, 0.62f, 0.86f)
            }
            GarpPage.ORDERS -> {
                for (y in listOf(0.24f, 0.5f, 0.76f)) {
                    drawCircle(color, radius = 1.5.dp.toPx(), center = Offset(w * 0.16f, h * y))
                    line(0.36f, y, 0.88f, y)
                }
            }
            GarpPage.ANALYTICS -> {
                line(0.14f, 0.82f, 0.14f, 0.42f)
                line(0.38f, 0.82f, 0.38f, 0.16f)
                line(0.62f, 0.82f, 0.62f, 0.52f)
                line(0.86f, 0.82f, 0.86f, 0.32f)
                line(0.08f, 0.86f, 0.92f, 0.86f)
            }
            GarpPage.ADD -> {
                line(0.5f, 0.14f, 0.5f, 0.86f)
                line(0.14f, 0.5f, 0.86f, 0.5f)
            }
        }
    }
}

@Composable
fun GarpBottomBar(store: GarpStore) {
    val c = LocalGarpColors.current
    Column(Modifier.fillMaxWidth().background(c.surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 8.dp),
        ) {
            GarpPage.values().forEach { p ->
                val active = store.page == p
                val tint by animateColorAsState(
                    targetValue = if (active) c.greenDark else c.faint,
                    animationSpec = tween(200),
                    label = "navTint",
                )
                val pill by animateColorAsState(
                    targetValue = if (active) c.greenTint else Color.Transparent,
                    animationSpec = tween(200),
                    label = "navPill",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pill)
                        .clickable { store.page = p },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box {
                            NavGlyph(p, tint, Modifier.size(22.dp))
                            if (p == GarpPage.MAP) {
                                val count = store.activeOrders.size
                                if (count > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(start = 12.dp)
                                            .size(16.dp)
                                            .background(c.green, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = count.toString(),
                                            color = c.onGreen,
                                            fontFamily = GarpMono,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.5.sp,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = p.label,
                            color = tint,
                            fontFamily = GarpDisplay,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ToastOverlay(store: GarpStore, bottomPadding: Dp = 16.dp) {
    val c = LocalGarpColors.current
    val toast = store.toast ?: return
    LaunchedEffect(toast.id) {
        delay(3200)
        store.clearToast(toast.id)
    }
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = bottomPadding),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .shadow(10.dp, RoundedCornerShape(999.dp), clip = false)
                .background(if (toast.error) c.coral else c.ink, RoundedCornerShape(999.dp))
                .padding(horizontal = 16.dp, vertical = 11.dp),
        ) {
            Text(
                text = toast.text,
                color = if (toast.error) Color.White else c.surface,
                fontFamily = GarpDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
            )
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
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
            SurfaceCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(22.dp)) {
                Text(
                    text = req.title,
                    color = c.ink,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = req.body,
                    color = c.muted,
                    fontFamily = GarpDisplay,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    GarpButton("Batal", { store.dismissConfirm() }, primary = false, small = true)
                    Spacer(Modifier.width(8.dp))
                    GarpButton(req.okLabel, { store.confirmDelete() }, danger = true, small = true)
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
            SurfaceCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(22.dp)) {
                Text(
                    text = "Alamat Server GARP",
                    color = c.ink,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    letterSpacing = (-0.3).sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Masukkan URL server GARP kamu, misalnya https://track.domainkamu.com atau http://192.168.1.10:3000.",
                    color = c.muted,
                    fontFamily = GarpDisplay,
                    fontSize = 13.sp,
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
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (store.serverUrl.isNotBlank()) {
                        GarpButton("Batal", { store.showSettings = false }, primary = false, small = true)
                        Spacer(Modifier.width(8.dp))
                    }
                    GarpButton("Simpan & Buka", { store.updateServerUrl(draft) }, enabled = draft.isNotBlank(), small = true)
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
        modifier = Modifier.fillMaxSize().background(c.bg).padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(12.dp)
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "GARP",
                    color = c.ink,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    letterSpacing = (-0.4).sp,
                )
            }
            Spacer(Modifier.height(18.dp))
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                padding = PaddingValues(24.dp),
            ) {
                Text(
                    text = "Hubungkan ke Server GARP",
                    color = c.ink,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 23.sp,
                    lineHeight = 28.sp,
                    letterSpacing = (-0.5).sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Masukkan alamat server GARP kamu (contoh: https://track.domainkamu.com atau http://192.168.1.10:3000).",
                    color = c.muted,
                    fontFamily = GarpDisplay,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                Spacer(Modifier.height(16.dp))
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
                )
            }
        }
    }
}
