package com.garp.tracker

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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

/* ==========================================================================
   ORDERS — airy list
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
    val pageSize = 15
    val total = filtered.size
    val pages = ((total + pageSize - 1) / pageSize).coerceAtLeast(1)
    LaunchedEffect(total) {
        if (page > pages) page = pages
    }
    val slice = filtered.drop((page - 1) * pageSize).take(pageSize)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Pesanan",
                    color = c.ink,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp,
                    letterSpacing = (-0.6).sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${all.size} tiket · ${counts["active"] ?: 0} aktif",
                    color = c.muted,
                    fontFamily = GarpDisplay,
                    fontSize = 12.5.sp,
                )
            }
            GarpButton("Tempel link", { store.page = GarpPage.ADD }, small = true)
        }
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface, RoundedCornerShape(10.dp))
                .border(1.dp, c.border, RoundedCornerShape(10.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(11.dp))
            Icon(Icons.Filled.Search, contentDescription = null, tint = c.muted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            GarpInput(
                value = search,
                onValueChange = {
                    search = it
                    page = 1
                },
                modifier = Modifier.weight(1f),
                placeholder = "Cari merchant, kode, atau driver…",
                singleLine = true,
                filled = false,
                bordered = false,
                fontSize = 13.sp,
            )
        }
        Spacer(Modifier.height(12.dp))

        val filters = listOf(
            "all" to "Semua",
            "active" to "Aktif",
            "completed" to "Selesai",
            "cancelled" to "Batal",
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            for ((key, label) in filters) {
                val active = filter == key
                Column(
                    modifier = Modifier.clickable {
                        filter = key
                        page = 1
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = label,
                            color = if (active) c.ink else c.muted,
                            fontFamily = GarpDisplay,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp,
                        )
                        val count = counts[key] ?: 0
                        if (count > 0) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = count.toString(),
                                color = if (active) c.slate else c.faint,
                                fontFamily = GarpMono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (active) c.ink else Color.Transparent, RoundedCornerShape(2.dp)),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        Spacer(Modifier.height(12.dp))

        SurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            if (slice.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 44.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "TIDAK KETEMU",
                        color = c.faint,
                        fontFamily = GarpMono,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Belum ada tiket yang cocok",
                        color = c.ink,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Ubah filter atau kata kunci, atau tempel share link GrabFood baru.",
                        color = c.muted,
                        fontFamily = GarpDisplay,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                slice.forEachIndexed { index, order ->
                    key(order.id) {
                        OrderRow(
                            order = order,
                            rowColor = parseHexColor(store.colorFor(order.id)),
                            tick = tick,
                            onOpen = { store.drawerOrderId = order.id },
                        )
                    }
                    if (index < slice.lastIndex) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(c.borderSoft))
                    }
                }
            }

            if (total > pageSize) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderSoft))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val startIdx = (page - 1) * pageSize + 1
                    val endIdx = minOf(total, page * pageSize)
                    Text(
                        text = "$startIdx–$endIdx / $total",
                        color = c.muted,
                        fontFamily = GarpMono,
                        fontSize = 11.sp,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PagerButton("‹", enabled = page > 1) { page-- }
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .background(c.ink, RoundedCornerShape(8.dp))
                                .padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("$page/$pages", color = c.surface, fontFamily = GarpMono, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                        }
                        PagerButton("›", enabled = page < pages) { page++ }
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
            .height(30.dp)
            .background(c.surface, RoundedCornerShape(8.dp))
            .border(1.dp, c.border, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (enabled) c.ink else c.faint.copy(alpha = 0.5f),
            fontFamily = GarpDisplay,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun OrderRow(
    order: GarpOrder,
    rowColor: Color,
    tick: Int,
    onOpen: () -> Unit,
) {
    val c = LocalGarpColors.current
    val active = order.isActive
    val etaRem = GarpFormat.etaRemaining(order)
    val hasEta = active && etaRem != null && tick >= 0
    val sub = listOfNotNull(order.bookingCode ?: order.id, order.driverName).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(if (active) rowColor else c.border, CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = order.merchant ?: "Menunggu data…",
                color = c.ink,
                fontFamily = GarpDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = sub,
                color = c.muted,
                fontFamily = GarpMono,
                fontWeight = FontWeight.Medium,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        if (active) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (hasEta) GarpFormat.fmtEtaFor(order) else "—",
                    color = c.green,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = statusLabel(order.status),
                    color = c.muted,
                    fontFamily = GarpDisplay,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        } else {
            Text(
                text = GarpFormat.wibDateTime(order.createdAt),
                color = c.muted,
                fontFamily = GarpMono,
                fontWeight = FontWeight.Medium,
                fontSize = 10.5.sp,
                maxLines = 1,
            )
        }
    }
}

/* ==========================================================================
   RAPOR — hero stat + chart + lists
   ========================================================================== */

@Composable
fun AnalyticsScreen(store: GarpStore) {
    val c = LocalGarpColors.current
    var range by remember { mutableIntStateOf(30) }
    val stats = store.stats

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp),
    ) {
        Text(
            text = "Rapor",
            color = c.ink,
            fontFamily = GarpDisplay,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 26.sp,
            letterSpacing = (-0.6).sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Catatan pengantaran · WIB",
            color = c.muted,
            fontFamily = GarpDisplay,
            fontSize = 12.5.sp,
        )
        Spacer(Modifier.height(16.dp))

        if (stats == null) {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                padding = PaddingValues(22.dp),
            ) {
                Text(
                    text = "Menunggu data dari server…",
                    color = c.muted,
                    fontFamily = GarpDisplay,
                    fontSize = 13.sp,
                )
            }
            return@Column
        }

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            padding = PaddingValues(22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(c.green, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Hari ini",
                    color = c.muted,
                    fontFamily = GarpDisplay,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = GarpFormat.wibFullDate(stats.today),
                color = c.faint,
                fontFamily = GarpDisplay,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stats.todayCount.toString(),
                color = c.ink,
                fontFamily = GarpDisplay,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 64.sp,
                lineHeight = 66.sp,
                letterSpacing = (-2.5).sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (stats.active > 0) "${stats.active} pengantaran lagi jalan" else "Belum ada yang jalan saat ini",
                color = c.muted,
                fontFamily = GarpDisplay,
                fontSize = 12.5.sp,
            )
        }
        Spacer(Modifier.height(14.dp))

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            padding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        ) {
            SummaryRow("Sedang aktif", stats.active.toString())
            SummaryRow("Total pesanan", stats.total.toString())
            SummaryRow("Selesai", stats.completed.toString())
            SummaryRow("Batal", stats.cancelled.toString())
            SummaryRow("Estimasi nilai", GarpFormat.rupiah(stats.value))
            SummaryRow("Rata-rata tempuh", stats.avgEtaSeconds?.let { GarpFormat.fmtEta(it) } ?: "—", last = true)
        }
        Spacer(Modifier.height(14.dp))

        val series = GarpFormat.buildLastNDays(stats.daily, range)
        val sum = series.sumOf { it.count }
        val peak = series.maxByOrNull { it.count }
        val note = if (peak != null && peak.count > 0) {
            "$sum pesanan dalam $range hari · puncak ${peak.label} (${peak.count})"
        } else {
            "$sum pesanan dalam $range hari terakhir"
        }
        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            padding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Pesanan per hari",
                        color = c.ink,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = note,
                        color = c.muted,
                        fontFamily = GarpDisplay,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .background(c.surface2, RoundedCornerShape(9.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    for (r in listOf(7, 30, 90)) {
                        val active = range == r
                        Box(
                            modifier = Modifier
                                .height(28.dp)
                                .background(if (active) c.surface else Color.Transparent, RoundedCornerShape(7.dp))
                                .clip(RoundedCornerShape(7.dp))
                                .clickable { range = r }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${r}H",
                                color = if (active) c.ink else c.muted,
                                fontFamily = GarpMono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            DailyBarChart(series = series, animKey = range)
        }
        Spacer(Modifier.height(14.dp))

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            padding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                text = "Paling sering dipesan",
                color = c.ink,
                fontFamily = GarpDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
            Spacer(Modifier.height(6.dp))
            val top = stats.topMerchants.take(5)
            if (top.isEmpty()) {
                Text(
                    text = "Belum ada data merchant.",
                    color = c.muted,
                    fontFamily = GarpDisplay,
                    fontSize = 12.5.sp,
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
                            color = c.faint,
                            fontFamily = GarpMono,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.sp,
                            modifier = Modifier.width(22.dp),
                        )
                        Text(
                            text = m.name,
                            color = c.slate,
                            fontFamily = GarpDisplay,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${m.count}×",
                            color = c.ink,
                            fontFamily = GarpMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                        )
                    }
                    if (i < top.lastIndex) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderSoft))
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            padding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                text = "Distribusi status",
                color = c.ink,
                fontFamily = GarpDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
            Spacer(Modifier.height(12.dp))
            val bd = stats.statusBreakdown
            val rows = listOf(
                Triple("ontheway", "Melaju", c.green),
                Triple("allocated", "Ke resto", c.orange),
                Triple("prepare", "Disiapkan", c.blue),
                Triple("completed", "Selesai", c.slate),
                Triple("cancelled", "Batal", c.coral),
                Triple("expired", "Kedaluwarsa", c.faint),
            )
            val totalAll = (stats.total).coerceAtLeast(1)
            val segments = rows.filter { (bd[it.first] ?: 0) > 0 }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.track),
            ) {
                if (segments.isNotEmpty()) {
                    segments.forEach { seg ->
                        val count = bd[seg.first] ?: 0
                        Box(
                            Modifier
                                .weight((count.toFloat() / totalAll).coerceAtLeast(0.0001f))
                                .fillMaxHeight()
                                .background(seg.third),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            rows.chunked(2).forEachIndexed { rowIdx, pair ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = if (rowIdx < 2) 8.dp else 0.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    pair.forEach { (key, label, color) ->
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(8.dp).background(color, CircleShape))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                color = c.muted,
                                fontFamily = GarpDisplay,
                                fontSize = 11.5.sp,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                            Text(
                                text = (bd[key] ?: 0).toString(),
                                color = c.ink,
                                fontFamily = GarpMono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SummaryRow(label: String, value: String, last: Boolean = false) {
    val c = LocalGarpColors.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, color = c.muted, fontFamily = GarpDisplay, fontSize = 13.sp)
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                color = c.ink,
                fontFamily = GarpDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                maxLines = 1,
            )
        }
        if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderSoft))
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
    val gridColor = c.borderSoft
    val green = c.green

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(210.dp)) {
            Column(
                modifier = Modifier.width(22.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(maxVal.toString(), color = c.muted, fontFamily = GarpMono, fontSize = 9.5.sp)
                Text(mid.toString(), color = c.muted, fontFamily = GarpMono, fontSize = 9.5.sp)
                Text("0", color = c.muted, fontFamily = GarpMono, fontSize = 9.5.sp)
            }
            Spacer(Modifier.width(8.dp))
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
                val barW = (slot * 0.62f).coerceIn(2.dp.toPx(), 22.dp.toPx())
                val radius = 5.dp.toPx()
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
            modifier = Modifier.fillMaxWidth().padding(start = 30.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            indices.forEach { idx ->
                Text(
                    text = series.getOrNull(idx)?.label ?: "",
                    color = c.muted,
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
            .background(c.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp),
    ) {
        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            padding = PaddingValues(24.dp),
        ) {
            Text(
                text = "Tempel link Grab",
                color = c.ink,
                fontFamily = GarpDisplay,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                letterSpacing = (-0.5).sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Satu atau beberapa link sekaligus — tempel share text dari Grab juga bisa.",
                color = c.muted,
                fontFamily = GarpDisplay,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(16.dp))
            GarpInput(
                value = draft,
                onValueChange = {
                    draft = it
                    if (store.addFeedback != null) store.clearAddFeedback()
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Contoh: Lacak pesanan saya dari Dunia Sop Soetomo. https://app.grab.com/s/...",
                minHeight = 120.dp,
                mono = false,
                fontSize = 13.5.sp,
            )
            if (urls.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    urls.take(3).forEach { url ->
                        Box(
                            modifier = Modifier
                                .background(c.greenTint, RoundedCornerShape(999.dp))
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "✓ ${url.removePrefix("https://")}",
                                color = c.greenDark,
                                fontFamily = GarpMono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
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
                    modifier = Modifier.weight(1f),
                    enabled = draft.isNotBlank() && !store.addBusy,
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (store.addFeedbackError) c.coralTint else c.greenTint, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = fb,
                        color = if (store.addFeedbackError) c.coralInk else c.greenDark,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Isi contoh link dummy",
                color = c.muted,
                fontFamily = GarpDisplay,
                fontSize = 12.sp,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        draft = "Lacak pesanan saya dari Warung Soto Ambyar. https://app.grab.com/s/6fErEvQn"
                        if (store.addFeedback != null) store.clearAddFeedback()
                    }
                    .padding(vertical = 4.dp),
            )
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
        containerColor = c.surface,
        contentColor = c.ink,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(40.dp).height(4.dp).background(if (c.dark) Color(0xFF3A434E) else Color(0xFFD5DAE1), RoundedCornerShape(999.dp)))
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
                        text = order.bookingCode ?: order.id,
                        color = c.muted,
                        fontFamily = GarpMono,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = order.merchant ?: "Detail Tiket",
                        color = c.ink,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        lineHeight = 23.sp,
                        letterSpacing = (-0.3).sp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                RoundIconButton(
                    icon = Icons.Filled.Close,
                    contentDescription = "Tutup detail",
                    onClick = closeSheet,
                    size = 36.dp,
                    iconSize = 17.dp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Spacer(Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                DetailSectionTitle("Status")
                DetailKvRow("Keadaan") {
                    StatusPill(order.status)
                }
                order.statusMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                    DetailKvRow("Pesan", value = msg)
                }
                DetailKvRow(
                    "Estimasi tiba",
                    value = if (tick >= 0) GarpFormat.fmtEtaFor(order) else GarpFormat.fmtEtaFor(order),
                    mono = true,
                )
                if (order.multiStop) {
                    DetailKvRow("Pengantaran", value = "Double order (multi-stop)", valueColor = c.orangeInk)
                }
                Spacer(Modifier.height(14.dp))

                DetailSectionTitle("Driver & Kendaraan")
                DetailKvRow(
                    "Nama",
                    value = (order.driverName ?: "—") + (order.driverRating?.let { " ★ ${"%.1f".format(it)}" } ?: ""),
                )
                DetailKvRow("Kendaraan", value = order.driverVehicle ?: "—")
                DetailKvRow("Plat nomor", value = order.driverPlate ?: "—", mono = true)
                DetailKvRow("Tujuan", value = order.destText ?: "—")
                Spacer(Modifier.height(14.dp))

                DetailSectionTitle("Waktu (WIB)")
                DetailKvRow("Masuk", value = GarpFormat.wibDateTime(order.createdAt), mono = true)
                DetailKvRow("Diperbarui", value = GarpFormat.wibDateTime(order.updatedAt), mono = true)
                order.completeTime?.let { ct ->
                    DetailKvRow("Selesai", value = GarpFormat.wibDateTime(ct), mono = true)
                }
                Spacer(Modifier.height(14.dp))

                DetailSectionTitle("Log Aktivitas")
                if (order.events.isEmpty()) {
                    Text(
                        text = "Belum ada riwayat kejadian.",
                        color = c.muted,
                        fontFamily = GarpDisplay,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        order.events.forEach { ev ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                Box(
                                    Modifier
                                        .padding(top = 4.dp)
                                        .size(8.dp)
                                        .background(c.green, CircleShape),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = GarpFormat.wibTime(ev.ts),
                                        color = c.faint,
                                        fontFamily = GarpMono,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.sp,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = ev.text,
                                        color = c.slate,
                                        fontFamily = GarpDisplay,
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                GarpButton("Hapus", { store.askDelete(order) }, ghost = true, small = true)
                Spacer(Modifier.weight(1f))
                val grabLink = order.link
                if (!grabLink.isNullOrBlank()) {
                    GarpButton("Buka Grab", { openExternalUrl(context, grabLink) }, primary = false, small = true)
                    Spacer(Modifier.width(8.dp))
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
        text = text,
        color = c.faint,
        fontFamily = GarpDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        modifier = Modifier.padding(bottom = 4.dp),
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
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = label,
                color = c.muted,
                fontFamily = GarpDisplay,
                fontSize = 13.sp,
            )
            Spacer(Modifier.weight(1f))
            if (content != null) {
                content()
            } else {
                Text(
                    text = value ?: "—",
                    color = valueColor ?: c.ink,
                    fontFamily = if (mono) GarpMono else GarpDisplay,
                    fontWeight = if (mono) FontWeight.Medium else FontWeight.Medium,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(max = 220.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderSoft))
    }
}
