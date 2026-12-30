package com.garp.tracker

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun rememberSecondTick(): Int {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            tick++
        }
    }
    return tick
}

@Composable
private fun KickerRow(label: String, idx: String, modifier: Modifier = Modifier) {
    val c = LocalGarpColors.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label.uppercase(),
            color = c.ink3,
            fontFamily = GarpMono,
            fontSize = 9.5.sp,
            letterSpacing = 1.4.sp,
        )
        Text(
            text = " / ",
            color = c.green,
            fontFamily = GarpMono,
            fontSize = 9.5.sp,
            letterSpacing = 1.4.sp,
        )
        Text(
            text = idx,
            color = c.ink3,
            fontFamily = GarpMono,
            fontSize = 9.5.sp,
            letterSpacing = 1.4.sp,
        )
    }
}

@Composable
fun OrderStatusPill(status: String, text: String, modifier: Modifier = Modifier, rotated: Boolean = false) {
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
    val shape = RoundedCornerShape(3.dp)
    var m = modifier
    if (rotated) m = m.rotate(-1.5f)
    Box(
        modifier = m
            .background(bg, shape)
            .border(1.5.dp, fg, shape)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = text.uppercase(),
            color = fg,
            fontFamily = GarpMono,
            fontWeight = FontWeight.Medium,
            fontSize = 8.5.sp,
            letterSpacing = 0.5.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun SubtleButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color? = null) {
    val c = LocalGarpColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .border(1.5.dp, c.line2, RoundedCornerShape(5.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            color = color ?: c.ink,
            fontFamily = GarpDisplay,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

/* ==========================================================================
   ORDERS LEDGER
   ========================================================================== */

@Composable
fun OrdersScreen(store: GarpStore) {
    val c = LocalGarpColors.current
    val tick = rememberSecondTick()
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var page by remember { mutableIntStateOf(1) }

    val all = store.sortedOrders
    val counts = mapOf(
        "all" to all.size,
        "active" to all.count { it.isActive },
        "completed" to all.count { it.status in COMPLETED_STATUSES },
        "cancelled" to all.count { it.status in CANCELLED_STATUSES },
    )
    val q = search.trim().lowercase()
    val filtered = all.filter { o ->
        if (filter == "active" && !o.isActive) return@filter false
        if (filter == "completed" && o.status !in COMPLETED_STATUSES) return@filter false
        if (filter == "cancelled" && o.status !in CANCELLED_STATUSES) return@filter false
        if (q.isNotEmpty()) {
            val hay = listOfNotNull(o.merchant, o.bookingCode, o.driverName, o.destText, o.id)
                .joinToString(" ").lowercase()
            if (!hay.contains(q)) return@filter false
        }
        true
    }
    val pageSize = 20
    val total = filtered.size
    val pages = ((total + pageSize - 1) / pageSize).coerceAtLeast(1)
    LaunchedEffect(total) {
        if (page > pages) page = pages
    }
    val slice = filtered.drop((page - 1) * pageSize).take(pageSize)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.paper)
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 18.dp, bottom = 24.dp),
    ) {
        KickerRow("Buku pesanan", "02")
        Spacer(Modifier.height(7.dp))
        Text(
            text = "Semua tiket",
            color = c.ink,
            fontFamily = GarpDisplay,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 32.sp,
            lineHeight = 33.sp,
            letterSpacing = (-1.1).sp,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = "${all.size} tiket · ${counts["active"] ?: 0} aktif",
            color = c.ink2,
            fontFamily = GarpDisplay,
            fontSize = 12.5.sp,
        )
        Spacer(Modifier.height(16.dp))

        ShadowBox(
            modifier = Modifier.fillMaxWidth(),
            bg = c.card,
            border = c.ink,
            shadow = c.ink,
            offset = 4.dp,
            radius = 8.dp,
            contentPadding = PaddingValues(0.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Column(Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.paper2)
                        .padding(12.dp),
                ) {
                    GarpInput(
                        value = search,
                        onValueChange = {
                            search = it
                            page = 1
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "Cari merchant, kode, atau driver…",
                        singleLine = true,
                        fontSize = 11.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val filters = listOf(
                            "all" to "Semua",
                            "active" to "Aktif",
                            "completed" to "Selesai",
                            "cancelled" to "Batal",
                        )
                        for ((key, label) in filters) {
                            val active = filter == key
                            val count = counts[key] ?: 0
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) c.ink else Color.Transparent)
                                    .clickable {
                                        filter = key
                                        page = 1
                                    }
                                    .padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = label.uppercase(),
                                    color = if (active) c.paper else c.ink2,
                                    fontFamily = GarpMono,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.5.sp,
                                )
                                if (count > 0) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = count.toString(),
                                        color = if (active) c.paper.copy(alpha = 0.65f) else c.ink3.copy(alpha = 0.7f),
                                        fontFamily = GarpMono,
                                        fontSize = 9.sp,
                                    )
                                }
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.5.dp).background(c.ink))

                if (slice.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Kicker("TIDAK KETEMU")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Belum ada tiket yang cocok",
                            color = c.ink,
                            fontFamily = GarpDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = (-0.5).sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Ubah filter atau kata kunci, atau tempel share link GrabFood baru.",
                            color = c.ink2,
                            fontFamily = GarpDisplay,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        GarpButton("Tempel link Grab", { store.page = GarpPage.ADD }, trailing = "→")
                    }
                } else {
                    slice.forEachIndexed { index, order ->
                        key(order.id) {
                            OrderRow(
                                order = order,
                                rowColor = parseHexColor(store.colorFor(order.id)),
                                tick = tick,
                                onOpen = { store.drawerOrderId = order.id },
                                onPeta = {
                                    store.selectedId = order.id
                                    store.page = GarpPage.MAP
                                },
                                onDelete = { store.askDelete(order) },
                            )
                            if (index < slice.lastIndex) {
                                DashedLine(color = c.line2)
                            }
                        }
                    }
                }

                if (total > pageSize) {
                    Box(Modifier.fillMaxWidth().height(1.5.dp).background(c.ink))
                    Row(
                        modifier = Modifier.fillMaxWidth().background(c.paper2).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val startIdx = (page - 1) * pageSize + 1
                        val endIdx = minOf(total, page * pageSize)
                        Text(
                            text = "$startIdx–$endIdx / $total",
                            color = c.ink3,
                            fontFamily = GarpMono,
                            fontSize = 9.5.sp,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            PagerButton("‹", enabled = page > 1) { page-- }
                            Box(
                                modifier = Modifier
                                    .background(c.ink, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                            ) {
                                Text("$page/$pages", color = c.paper, fontFamily = GarpMono, fontSize = 10.5.sp)
                            }
                            PagerButton("›", enabled = page < pages) { page++ }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PagerButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalGarpColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(c.card)
            .border(1.5.dp, c.ink, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            color = if (enabled) c.ink else c.ink3.copy(alpha = 0.4f),
            fontFamily = GarpMono,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun OrderRow(
    order: GarpOrder,
    rowColor: Color,
    tick: Int,
    onOpen: () -> Unit,
    onPeta: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalGarpColors.current
    val active = order.isActive
    val etaRem = GarpFormat.etaRemaining(order)
    val hasEta = active && etaRem != null && tick >= 0
    val statusText = statusLabel(order.status) + if (hasEta) " · ${GarpFormat.fmtEtaShortFor(order)}" else ""
    val compactInfo = listOfNotNull(
        GarpFormat.wibDateTime(order.createdAt),
        order.driverName ?: order.bookingCode ?: order.id,
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.card)
            .drawBehind {
                if (active) {
                    drawRect(
                        color = rowColor,
                        topLeft = Offset(0f, 10.dp.toPx()),
                        size = Size(3.dp.toPx(), (size.height - 20.dp.toPx()).coerceAtLeast(0f)),
                    )
                }
            }
            .clickable { onOpen() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (active) {
                    Box(Modifier.size(7.dp).background(rowColor, RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = order.merchant ?: "Menunggu data…",
                    color = c.ink,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = compactInfo,
                color = c.ink3,
                fontFamily = GarpMono,
                fontSize = 9.5.sp,
                lineHeight = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            OrderStatusPill(order.status, statusText)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (active) {
                    GarpButton("Peta", onPeta, primary = false, small = true)
                }
                SubtleButton("Hapus", onDelete)
            }
        }
    }
}

/* ==========================================================================
   ANALYTICS LEDGER
   ========================================================================== */

@Composable
fun AnalyticsScreen(store: GarpStore) {
    val c = LocalGarpColors.current
    var range by remember { mutableIntStateOf(30) }
    val stats = store.stats

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.paper)
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 18.dp, bottom = 24.dp),
    ) {
        KickerRow("Rapor", "03")
        Spacer(Modifier.height(7.dp))
        Text(
            text = "Rapor pengantaran",
            color = c.ink,
            fontFamily = GarpDisplay,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 32.sp,
            lineHeight = 33.sp,
            letterSpacing = (-1.1).sp,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = "Catatan aktivitas pengantaran (WIB)",
            color = c.ink2,
            fontFamily = GarpDisplay,
            fontSize = 12.5.sp,
        )
        Spacer(Modifier.height(16.dp))

        if (stats == null) {
            ShadowBox(
                modifier = Modifier.fillMaxWidth(),
                bg = c.card,
                border = c.ink,
                shadow = c.ink,
                offset = 4.dp,
                radius = 8.dp,
                contentPadding = PaddingValues(20.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Kicker("RAPOR")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Menunggu data dari server…",
                        color = c.ink2,
                        fontFamily = GarpDisplay,
                        fontSize = 13.sp,
                    )
                }
            }
            return@Column
        }

        // Hero stat
        ShadowBox(
            modifier = Modifier.fillMaxWidth(),
            bg = c.card,
            border = c.ink,
            shadow = c.ink,
            offset = 5.dp,
            radius = 8.dp,
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 18.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Box(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "HARI INI",
                            color = c.ink2,
                            fontFamily = GarpMono,
                            fontSize = 9.5.sp,
                            letterSpacing = 1.4.sp,
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.size(6.dp).background(c.green, CircleShape))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = GarpFormat.wibFullDate(stats.today),
                        color = c.ink3,
                        fontFamily = GarpDisplay,
                        fontSize = 12.5.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stats.todayCount.toString(),
                        color = c.ink,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 78.sp,
                        lineHeight = 78.sp,
                        letterSpacing = (-4.2).sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (stats.active > 0) "${stats.active} pengantaran lagi jalan" else "Belum ada yang jalan saat ini",
                        color = c.ink2,
                        fontFamily = GarpDisplay,
                        fontSize = 12.5.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .rotate(9f)
                        .size(54.dp)
                        .border(1.5.dp, c.ink.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "WIB",
                        color = c.ink2,
                        fontFamily = GarpMono,
                        fontSize = 8.5.sp,
                        letterSpacing = 1.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // Receipt card
        ShadowBox(
            modifier = Modifier.fillMaxWidth(),
            bg = c.card,
            border = c.ink,
            shadow = c.ink,
            offset = 5.dp,
            radius = 8.dp,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("RINGKASAN", color = c.ink3, fontFamily = GarpMono, fontSize = 8.5.sp, letterSpacing = 1.3.sp)
                    Text("GARP / WIB", color = c.ink3, fontFamily = GarpMono, fontSize = 8.5.sp, letterSpacing = 1.3.sp)
                }
                Spacer(Modifier.height(8.dp))
                DashedLine(color = c.line2)
                Spacer(Modifier.height(4.dp))
                LedgerRow("Sedang aktif", stats.active.toString())
                LedgerRow("Total pesanan", stats.total.toString())
                LedgerRow("Selesai", stats.completed.toString())
                LedgerRow("Batal", stats.cancelled.toString())
                LedgerRow("Estimasi nilai", GarpFormat.rupiah(stats.value))
                LedgerRow("Rata-rata tempuh", stats.avgEtaSeconds?.let { GarpFormat.fmtEta(it) } ?: "—")
            }
        }
        Spacer(Modifier.height(16.dp))

        // Daily chart card
        val series = GarpFormat.buildLastNDays(stats.daily, range)
        val sum = series.sumOf { it.count }
        val peak = series.maxByOrNull { it.count }
        val note = if (peak != null && peak.count > 0) {
            "$sum pesanan dalam $range hari · puncak ${peak.label} (${peak.count})"
        } else {
            "$sum pesanan dalam $range hari terakhir"
        }
        ShadowBox(
            modifier = Modifier.fillMaxWidth(),
            bg = c.card,
            border = c.ink,
            shadow = c.ink,
            offset = 5.dp,
            radius = 8.dp,
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Pesanan per hari",
                            color = c.ink,
                            fontFamily = GarpDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            letterSpacing = (-0.3).sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = note,
                            color = c.ink3,
                            fontFamily = GarpDisplay,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (r in listOf(7, 30, 90)) {
                            val active = range == r
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (active) c.ink else Color.Transparent)
                                    .border(1.5.dp, if (active) c.ink else c.line2, RoundedCornerShape(3.dp))
                                    .clickable { range = r }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "${r}H",
                                    color = if (active) c.paper else c.ink2,
                                    fontFamily = GarpMono,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.4.sp,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                DailyBarChart(series = series, animKey = range)
            }
        }
        Spacer(Modifier.height(16.dp))

        // Top merchants
        ShadowBox(
            modifier = Modifier.fillMaxWidth(),
            bg = c.card,
            border = c.ink,
            shadow = c.ink,
            offset = 5.dp,
            radius = 8.dp,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = "Paling sering dipesan",
                    color = c.ink,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = (-0.3).sp,
                )
                Spacer(Modifier.height(8.dp))
                val top = stats.topMerchants.take(5)
                if (top.isEmpty()) {
                    Text(
                        text = "Belum ada data merchant.",
                        color = c.ink3,
                        fontFamily = GarpDisplay,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    top.forEachIndexed { i, m ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "%02d".format(i + 1),
                                color = c.ink3,
                                fontFamily = GarpMono,
                                fontSize = 9.sp,
                                modifier = Modifier.width(22.dp),
                            )
                            Text(
                                text = m.name,
                                color = c.ink,
                                fontFamily = GarpDisplay,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            DottedLeader(Modifier.width(24.dp).padding(horizontal = 5.dp))
                            Text(
                                text = "${m.count}×",
                                color = c.ink,
                                fontFamily = GarpMono,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                            )
                        }
                        if (i < top.lastIndex) DashedLine(color = c.line, strokeWidth = 1.dp)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // Status distribution
        ShadowBox(
            modifier = Modifier.fillMaxWidth(),
            bg = c.card,
            border = c.ink,
            shadow = c.ink,
            offset = 5.dp,
            radius = 8.dp,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = "Distribusi status",
                    color = c.ink,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = (-0.3).sp,
                )
                Spacer(Modifier.height(12.dp))
                val bd = stats.statusBreakdown
                val rows = listOf(
                    Triple("ontheway", "Melaju", c.green),
                    Triple("allocated", "Ke resto", c.blue),
                    Triple("prepare", "Disiapkan", c.amber),
                    Triple("completed", "Selesai", c.ink3),
                    Triple("cancelled", "Batal", c.red),
                    Triple("expired", "Kedaluwarsa", c.line2),
                )
                val totalAll = (stats.total).coerceAtLeast(1)
                val segments = rows.filter { (bd[it.first] ?: 0) > 0 }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(c.paper2)
                        .border(1.5.dp, c.ink, RoundedCornerShape(3.dp)),
                ) {
                    if (segments.isEmpty()) {
                        Box(Modifier.fillMaxSize().background(c.paper2))
                    } else {
                        segments.forEachIndexed { i, seg ->
                            val count = bd[seg.first] ?: 0
                            Box(
                                Modifier
                                    .weight((count.toFloat() / totalAll).coerceAtLeast(0.0001f))
                                    .fillMaxHeight()
                                    .background(seg.third),
                            )
                            if (i < segments.lastIndex) {
                                Box(Modifier.width(1.dp).fillMaxHeight().background(c.ink))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                rows.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        pair.forEach { (key, label, color) ->
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(9.dp)
                                        .background(color, RoundedCornerShape(2.dp))
                                        .border(1.dp, c.ink, RoundedCornerShape(2.dp)),
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = label,
                                    color = c.ink2,
                                    fontFamily = GarpDisplay,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                )
                                Text(
                                    text = (bd[key] ?: 0).toString(),
                                    color = c.ink,
                                    fontFamily = GarpMono,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.5.sp,
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DailyBarChart(series: List<DayPoint>, animKey: Int, modifier: Modifier = Modifier) {
    val c = LocalGarpColors.current
    val maxVal = (series.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val mid = maxVal / 2
    var progress by remember(animKey) { mutableFloatStateOf(0f) }
    LaunchedEffect(animKey) {
        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        ) { value, _ ->
            progress = value
        }
    }
    val gridColor = c.line2.copy(alpha = 0.45f)
    val green = c.green
    val ink = c.ink

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(210.dp)) {
            Column(
                modifier = Modifier.width(22.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(maxVal.toString(), color = c.ink3, fontFamily = GarpMono, fontSize = 9.5.sp)
                Text(mid.toString(), color = c.ink3, fontFamily = GarpMono, fontSize = 9.5.sp)
                Text("0", color = c.ink3, fontFamily = GarpMono, fontSize = 9.5.sp)
            }
            Spacer(Modifier.width(7.dp))
            Canvas(Modifier.weight(1f).fillMaxHeight()) {
                val w = size.width
                val h = size.height
                val inset = 0.75.dp.toPx()
                for (i in 0..2) {
                    val y = inset + (h - inset * 2f) * i / 2f
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }
                val n = series.size
                if (n == 0) return@Canvas
                val baseY = h - inset
                val chartH = h - inset * 2f
                val slot = w / n
                val barW = (slot * 0.62f).coerceIn(1.8.dp.toPx(), 20.dp.toPx())
                val radius = 2.dp.toPx()
                for (i in 0 until n) {
                    val count = series[i].count
                    if (count <= 0) continue
                    val bh = (count.toFloat() / maxVal) * chartH * progress
                    if (bh <= 0f) continue
                    val cx = if (n == 1) w / 2f else (w - barW) * i / (n - 1f) + barW / 2f
                    val left = (cx - barW / 2f).coerceIn(0f, (w - barW).coerceAtLeast(0f))
                    val top = baseY - bh
                    drawRoundRect(
                        color = green,
                        topLeft = Offset(left, top),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                    drawRoundRect(
                        color = ink,
                        topLeft = Offset(left, top),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        val n = series.size
        val tickCount = when {
            n <= 7 -> n
            n <= 30 -> 5
            else -> 6
        }
        val indices: List<Int> = if (n <= tickCount) (0 until n).toList() else {
            val out = mutableListOf<Int>()
            for (k in 0 until tickCount) {
                out.add((k * (n - 1) / (tickCount - 1f)).roundToInt())
            }
            out.distinct()
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 29.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            indices.forEach { idx ->
                Text(
                    text = series.getOrNull(idx)?.label ?: "",
                    color = c.ink3,
                    fontFamily = GarpMono,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/* ==========================================================================
   ADD LINK
   ========================================================================== */

@Composable
fun AddScreen(store: GarpStore) {
    val c = LocalGarpColors.current
    val clipboard = LocalClipboardManager.current
    var draft by remember { mutableStateOf("") }
    val urls = detectGrabUrls(draft)

    LaunchedEffect(Unit) {
        if (store.addFeedback != null) store.clearAddFeedback()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.paper)
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 24.dp),
    ) {
        ShadowBox(
            modifier = Modifier.fillMaxWidth(),
            bg = c.card,
            border = c.ink,
            shadow = c.ink,
            offset = 4.dp,
            radius = 8.dp,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Column(Modifier.fillMaxWidth()) {
                KickerRow("Tempel", "04")
                Spacer(Modifier.height(7.dp))
                Text(
                    text = "Tempel link Grab",
                    color = c.ink,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 27.sp,
                    lineHeight = 28.sp,
                    letterSpacing = (-0.9).sp,
                )
                Spacer(Modifier.height(14.dp))
                GarpInput(
                    value = draft,
                    onValueChange = {
                        draft = it
                        if (store.addFeedback != null) store.clearAddFeedback()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "Contoh: Lacak pesanan saya dari Warung Soto Ambyar. https://app.grab.com/s/6fErEvQn",
                    minHeight = 104.dp,
                    mono = true,
                    fontSize = 11.5.sp,
                )
                if (urls.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        urls.take(3).forEach { url ->
                            Row(
                                modifier = Modifier
                                    .background(c.greenSoft, RoundedCornerShape(3.dp))
                                    .border(1.5.dp, c.green, RoundedCornerShape(3.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "✓ ${url.removePrefix("https://")}",
                                    color = c.green,
                                    fontFamily = GarpMono,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GarpButton(
                        text = if (store.addBusy) "Menghubungkan…" else "Pantau",
                        onClick = { store.addOrderFromText(draft) },
                        enabled = draft.isNotBlank() && !store.addBusy,
                        trailing = if (store.addBusy) null else "→",
                    )
                    GarpButton(
                        text = "Tempel clipboard",
                        onClick = {
                            val text = runCatching { clipboard.getText()?.text }.getOrNull()
                            if (!text.isNullOrBlank()) {
                                draft = text
                                if (store.addFeedback != null) store.clearAddFeedback()
                            } else {
                                store.showToast("Izinkan akses clipboard atau tempel manual", error = true)
                            }
                        },
                        primary = false,
                    )
                }
                store.addFeedback?.let { fb ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = fb,
                        color = if (store.addFeedbackError) c.red else c.green,
                        fontFamily = GarpMono,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Isi contoh link dummy",
                    color = c.ink3,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .clickable {
                            draft = "Lacak pesanan saya dari Warung Soto Ambyar. https://app.grab.com/s/6fErEvQn"
                            if (store.addFeedback != null) store.clearAddFeedback()
                        }
                        .padding(vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/* ==========================================================================
   ORDER DETAIL SHEET
   ========================================================================== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSheet(store: GarpStore) {
    val orderId = store.drawerOrderId ?: return
    val order = store.orders[orderId] ?: return
    val c = LocalGarpColors.current
    val context = LocalContext.current
    val tick = rememberSecondTick()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val closeSheet = {
        scope.launch {
            runCatching { sheetState.hide() }
            store.drawerOrderId = null
        }
        Unit
    }

    ModalBottomSheet(
        onDismissRequest = { store.drawerOrderId = null },
        sheetState = sheetState,
        containerColor = c.card,
        contentColor = c.ink,
        shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
        dragHandle = {
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(44.dp).height(4.dp).background(c.ink.copy(alpha = 0.32f), RoundedCornerShape(2.dp)))
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = (order.bookingCode ?: order.id).uppercase(),
                        color = c.ink3,
                        fontFamily = GarpMono,
                        fontSize = 9.sp,
                        letterSpacing = 1.2.sp,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = order.merchant ?: "Detail Tiket",
                        color = c.ink,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        lineHeight = 24.sp,
                        letterSpacing = (-0.6).sp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                ShadowBox(
                    modifier = Modifier.size(34.dp),
                    bg = c.card,
                    border = c.ink,
                    shadow = c.ink,
                    offset = 2.dp,
                    radius = 5.dp,
                    contentPadding = PaddingValues(0.dp),
                    onClick = closeSheet,
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Tutup detail", tint = c.ink, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            DashedLine(color = c.line2)
            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                DetailSectionTitle("Status")
                DetailKvRow("Keadaan") {
                    OrderStatusPill(order.status, statusLabel(order.status))
                }
                order.statusMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                    DetailKvRow("Pesan", value = msg)
                }
                DetailKvRow("Estimasi tiba", value = if (tick >= 0) GarpFormat.fmtEtaFor(order) else GarpFormat.fmtEtaFor(order), mono = true)
                if (order.multiStop) {
                    DetailKvRow("Pengantaran", value = "Double order (multi-stop)", valueColor = c.amber)
                }
                Spacer(Modifier.height(12.dp))

                DetailSectionTitle("Driver & Kendaraan")
                DetailKvRow(
                    "Nama",
                    value = (order.driverName ?: "—") + (order.driverRating?.let { " ★ ${"%.1f".format(it)}" } ?: ""),
                )
                DetailKvRow("Kendaraan", value = order.driverVehicle ?: "—")
                DetailKvRow("Plat nomor", value = order.driverPlate ?: "—", mono = true)
                DetailKvRow("Tujuan", value = order.destText ?: "—")
                Spacer(Modifier.height(12.dp))

                DetailSectionTitle("Waktu (WIB)")
                DetailKvRow("Masuk", value = GarpFormat.wibDateTime(order.createdAt), mono = true)
                DetailKvRow("Diperbarui", value = GarpFormat.wibDateTime(order.updatedAt), mono = true)
                order.completeTime?.let { ct ->
                    DetailKvRow("Selesai", value = GarpFormat.wibDateTime(ct), mono = true)
                }
                Spacer(Modifier.height(12.dp))

                DetailSectionTitle("Log Aktivitas")
                if (order.events.isEmpty()) {
                    Text(
                        text = "Belum ada riwayat kejadian.",
                        color = c.ink3,
                        fontFamily = GarpDisplay,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                } else {
                    Box(Modifier.fillMaxWidth()) {
                        Canvas(Modifier.matchParentSize()) {
                            val x = 3.5.dp.toPx()
                            drawLine(
                                color = c.line2,
                                start = Offset(x, 6.dp.toPx()),
                                end = Offset(x, (size.height - 6.dp.toPx()).coerceAtLeast(0f)),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            order.events.forEach { ev ->
                                Row(Modifier.fillMaxWidth()) {
                                    Box(
                                        Modifier
                                            .padding(top = 3.dp)
                                            .size(8.dp)
                                            .background(c.green, RoundedCornerShape(2.dp))
                                            .border(1.5.dp, c.ink, RoundedCornerShape(2.dp)),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = GarpFormat.wibTime(ev.ts),
                                            color = c.ink3,
                                            fontFamily = GarpMono,
                                            fontSize = 9.5.sp,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = ev.text,
                                            color = c.ink2,
                                            fontFamily = GarpDisplay,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.5.dp).background(c.ink))
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SubtleButton("Hapus", { store.askDelete(order) }, color = c.red)
                Spacer(Modifier.weight(1f))
                val grabLink = order.link
                if (!grabLink.isNullOrBlank()) {
                    GarpButton("Buka Grab", { openExternalUrl(context, grabLink) }, primary = false, small = true)
                    Spacer(Modifier.width(6.dp))
                }
                if (order.isActive) {
                    GarpButton(
                        text = "Lihat di Peta",
                        onClick = {
                            closeSheet()
                            store.selectedId = order.id
                            store.page = GarpPage.MAP
                        },
                        small = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailSectionTitle(text: String) {
    val c = LocalGarpColors.current
    Text(
        text = text.uppercase(),
        color = c.ink3,
        fontFamily = GarpMono,
        fontSize = 9.sp,
        letterSpacing = 1.3.sp,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun DetailKvRow(
    label: String,
    value: String? = null,
    mono: Boolean = false,
    valueColor: Color? = null,
    content: (@Composable () -> Unit)? = null,
) {
    val c = LocalGarpColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            color = c.ink2,
            fontFamily = GarpDisplay,
            fontSize = 12.5.sp,
        )
        DottedLeader(Modifier.weight(1f).padding(horizontal = 8.dp).padding(top = 8.dp))
        if (content != null) {
            content()
        } else {
            Text(
                text = value ?: "—",
                color = valueColor ?: c.ink,
                fontFamily = if (mono) GarpMono else GarpDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 210.dp),
            )
        }
    }
}
