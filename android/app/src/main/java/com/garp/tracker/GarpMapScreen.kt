package com.garp.tracker

import android.content.Context
import android.graphics.PointF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Projection
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.backgroundColor
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOutlineColor
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.roundToInt

private const val STYLE_PATH_LIGHT = "/api/map/ofm/styles/positron"
private const val STYLE_PATH_DARK = "/api/map/ofm/styles/dark"
private const val STYLE_DIRECT_LIGHT = "https://tiles.openfreemap.org/styles/positron"
private const val STYLE_DIRECT_DARK = "https://tiles.openfreemap.org/styles/dark"

private val DASH_SEQUENCE: List<Array<Float>> = listOf(
    arrayOf(0f, 4f, 3f), arrayOf(0.5f, 4f, 2.5f), arrayOf(1f, 4f, 2f), arrayOf(1.5f, 4f, 1.5f),
    arrayOf(2f, 4f, 1f), arrayOf(2.5f, 4f, 0.5f), arrayOf(3f, 4f, 0f), arrayOf(0f, 0.5f, 3f, 3.5f),
    arrayOf(0f, 1f, 3f, 3f), arrayOf(0f, 1.5f, 3f, 2.5f), arrayOf(0f, 2f, 3f, 2f),
    arrayOf(0f, 2.5f, 3f, 1.5f), arrayOf(0f, 3f, 3f, 1f), arrayOf(0f, 3.5f, 3f, 0.5f),
)

private fun headlineFor(order: GarpOrder): String = when (order.status) {
    "prepare" -> "Resto lagi siapin pesanan"
    "allocated" -> "Driver lagi ke resto"
    "ontheway" -> "Driver lagi ke lokasi"
    "completed", "delivered" -> "Pesanan udah sampai"
    "cancelled" -> "Pesanan dibatalin"
    "expired" -> "Pesanan kedaluwarsa"
    else -> order.statusMessage?.takeIf { it.isNotBlank() } ?: "Pesanan lagi diproses"
}

private fun shortDriverName(order: GarpOrder): String {
    val raw = order.driverName?.trim().orEmpty()
    return if (raw.isEmpty()) "Driver" else raw.split(Regex("\\s+")).first()
}

private fun stageFor(status: String): Int? = when (status) {
    "prepare" -> 0
    "allocated" -> 1
    "ontheway" -> 2
    "completed", "delivered" -> 3
    else -> null
}

private fun fitBottomDp(context: Context, cardHeightPx: Int, collapsed: Boolean): Int {
    val dm = context.resources.displayMetrics
    val cap = (dm.heightPixels / dm.density * 0.56f).toInt()
    val raw = if (cardHeightPx > 0) {
        ((cardHeightPx + 24 * dm.density) / dm.density).toInt()
    } else {
        if (collapsed) 175 else 430
    }
    return raw.coerceIn(140, cap.coerceAtLeast(140))
}

@Composable
fun MapScreen(store: GarpStore) {
    val c = LocalGarpColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tick = rememberSecondTick()

    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var cameraTick by remember { mutableIntStateOf(0) }
    var initialFitDone by remember { mutableStateOf(false) }
    var lastSelectionKey by remember { mutableStateOf<String?>(null) }
    var sheetCollapsed by remember { mutableStateOf(false) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    var cardHeightPx by remember { mutableIntStateOf(0) }
    var swipeAccum by remember { mutableFloatStateOf(0f) }

    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        MapView(context).apply { onCreate(null) }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { mapView.onStop() }
            runCatching { mapView.onDestroy() }
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            m.uiSettings.isCompassEnabled = false
            m.uiSettings.isRotateGesturesEnabled = false
            m.uiSettings.isTiltGesturesEnabled = false
            m.cameraPosition = CameraPosition.Builder()
                .target(LatLng(-6.2245, 106.8166))
                .zoom(13.2)
                .build()
            m.addOnCameraMoveListener { cameraTick++ }
            m.addOnCameraIdleListener { cameraTick++ }
            map = m
        }
    }

    LaunchedEffect(map, store.darkTheme, store.serverUrl) {
        val m = map ?: return@LaunchedEffect
        val dark = store.darkTheme
        val base = store.serverUrl.trimEnd('/')
        val proxyUrl = if (base.isNotBlank()) "$base${if (dark) STYLE_PATH_DARK else STYLE_PATH_LIGHT}" else null
        val directUrl = if (dark) STYLE_DIRECT_DARK else STYLE_DIRECT_LIGHT
        var usingProxy = proxyUrl != null
        styleReady = false

        fun loadStyle(url: String) {
            m.setStyle(Style.Builder().fromUri(url)) { loaded ->
                applyMapPalette(loaded, dark)
                setupRouteLayers(loaded, dark)
                updateRoutes(loaded, store)
                style = loaded
                styleReady = true
                if (!initialFitDone && store.activeOrders.isNotEmpty()) {
                    fitAllActive(m, context, store.activeOrders, fitBottomDp(context, cardHeightPx, sheetCollapsed))
                    initialFitDone = true
                }
            }
        }

        val failListener = MapView.OnDidFailLoadingMapListener {
            if (usingProxy) {
                usingProxy = false
                loadStyle(directUrl)
            } else {
                store.showToast("Peta gagal dimuat. Cek koneksi lalu coba lagi.", error = true)
            }
        }
        mapView.addOnDidFailLoadingMapListener(failListener)
        loadStyle(proxyUrl ?: directUrl)
        try {
            awaitCancellation()
        } finally {
            mapView.removeOnDidFailLoadingMapListener(failListener)
        }
    }

    LaunchedEffect(store.orders, store.selectedId, styleReady, store.darkTheme) {
        val s = style ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        updateRoutes(s, store)
    }

    LaunchedEffect(styleReady, store.orders) {
        if (!initialFitDone && styleReady && store.activeOrders.isNotEmpty()) {
            map?.let { fitAllActive(it, context, store.activeOrders, fitBottomDp(context, cardHeightPx, sheetCollapsed)) }
            initialFitDone = true
        }
    }

    LaunchedEffect(store.selectedId, sheetCollapsed, styleReady) {
        val m = map ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val order = store.selectedId?.let { store.orders[it] }?.takeIf { it.isActive } ?: return@LaunchedEffect
        val key = "${order.id}:$sheetCollapsed"
        if (lastSelectionKey == null || lastSelectionKey == key) {
            lastSelectionKey = key
            return@LaunchedEffect
        }
        lastSelectionKey = key
        delay(if (sheetCollapsed) 80 else 240)
        fitOrder(m, context, order, fitBottomDp(context, cardHeightPx, sheetCollapsed))
    }

    LaunchedEffect(styleReady, store.selectedId, store.page) {
        if (!styleReady) return@LaunchedEffect
        var step = 0
        while (true) {
            delay(90)
            if (store.page != GarpPage.MAP) continue
            val s = style ?: continue
            val order = store.selectedId?.let { store.orders[it] }?.takeIf { it.isActive } ?: continue
            step = (step + 1) % DASH_SEQUENCE.size
            (s.getLayer("routes-sel-dash") as? LineLayer)?.setProperties(lineDasharray(DASH_SEQUENCE[step]))
        }
    }

    val active = store.activeOrders
    val selected = store.selectedId?.let { store.orders[it] }?.takeIf { it.isActive }

    Box(Modifier.fillMaxSize().background(c.mapBg)) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        val m = map
        if (m != null) {
            MapMarkersOverlay(map = m, cameraTick = cameraTick, store = store)
        }

        // Floating map controls
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            RoundIconButton(
                icon = Icons.AutoMirrored.Filled.List,
                contentDescription = "Buka daftar pesanan",
                onClick = { store.page = GarpPage.ORDERS },
                modifier = Modifier.align(Alignment.TopStart),
            )
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (active.size > 1) {
                    FitAllPill(onClick = {
                        map?.let {
                            fitAllActive(it, context, store.activeOrders, fitBottomDp(context, cardHeightPx, sheetCollapsed))
                        }
                    })
                }
                RoundIconButton(
                    icon = Icons.Filled.Refresh,
                    contentDescription = "Refresh order",
                    onClick = { selected?.let { store.refreshOrder(it.id) } },
                )
                ThemeToggleButton(onClick = { store.toggleTheme() })
            }
        }

        if (selected != null) {
            val maxUp = with(density) { 120.dp.toPx() }
            val maxDown = with(density) { 160.dp.toPx() }
            val threshold = with(density) { 32.dp.toPx() }
            SurfaceCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .offset { IntOffset(0, dragPx.roundToInt()) }
                    .onGloballyPositioned { cardHeightPx = it.size.height }
                    .pointerInput(selected.id) {
                        detectHorizontalDragGestures(
                            onDragStart = { swipeAccum = 0f },
                            onDragEnd = {
                                if (swipeAccum < -70f) store.cycleSelection(1)
                                else if (swipeAccum > 70f) store.cycleSelection(-1)
                                swipeAccum = 0f
                            },
                            onDragCancel = { swipeAccum = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                swipeAccum += dragAmount
                            },
                        )
                    },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            ) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .pointerInput(sheetCollapsed) {
                                detectVerticalDragGestures(
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        val raw = dragPx + dragAmount
                                        dragPx = if (sheetCollapsed) raw.coerceIn(-maxUp, 0f) else raw.coerceIn(0f, maxDown)
                                    },
                                    onDragEnd = {
                                        if (sheetCollapsed && dragPx < -threshold) sheetCollapsed = false
                                        else if (!sheetCollapsed && dragPx > threshold) sheetCollapsed = true
                                        dragPx = 0f
                                    },
                                    onDragCancel = { dragPx = 0f },
                                )
                            }
                            .clickable { sheetCollapsed = !sheetCollapsed },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.width(40.dp).height(4.dp).background(if (c.dark) Color(0xFF3A434E) else Color(0xFFD5DAE1), RoundedCornerShape(999.dp)))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StatusPill(selected.status)
                        if (active.size > 1) {
                            val idx = active.indexOfFirst { it.id == selected.id }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PagerArrow(left = true) { store.cycleSelection(-1) }
                                Text(
                                    text = "${idx + 1} / ${active.size}",
                                    color = c.muted,
                                    fontFamily = GarpDisplay,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier.padding(horizontal = 7.dp),
                                )
                                PagerArrow(left = false) { store.cycleSelection(1) }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = headlineFor(selected),
                        color = c.ink,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        lineHeight = 27.sp,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    Spacer(Modifier.height(8.dp))

                    val rem = GarpFormat.etaRemaining(selected)
                    val etaSub: String
                    val etaText: String
                    if (rem != null && tick >= 0) {
                        val arrival = GarpFormat.arrivalClock(rem)
                        etaSub = when (selected.status) {
                            "allocated" -> "Driver sampai resto sekitar $arrival"
                            "prepare" -> "Siap diambil sekitar $arrival"
                            else -> "Sampai sekitar $arrival"
                        }
                        etaText = GarpFormat.fmtEta(rem)
                    } else {
                        etaSub = "Lagi nunggu estimasi dari Grab"
                        etaText = ""
                    }
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = etaSub,
                            color = c.muted,
                            fontFamily = GarpDisplay,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                        )
                        if (etaText.isNotEmpty()) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = etaText,
                                color = c.green,
                                fontFamily = GarpMono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val stage = stageFor(selected.status)
                        for (i in 0 until 4) {
                            val color = when {
                                stage == null -> c.track
                                stage == 3 || i < stage -> c.green
                                i == stage -> c.ink
                                else -> c.track
                            }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .background(color, RoundedCornerShape(999.dp)),
                            )
                        }
                    }

                    if (!sheetCollapsed) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                            Spacer(Modifier.height(16.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .background(c.surface2, RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.ShoppingCart,
                                        contentDescription = null,
                                        tint = c.slate,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = selected.merchant ?: "Menunggu data merchant…",
                                        color = c.ink,
                                        fontFamily = GarpDisplay,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = selected.bookingCode ?: selected.shortCode ?: selected.id,
                                        color = c.muted,
                                        fontFamily = GarpMono,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                    )
                                }
                            }

                            if (selected.multiStop) {
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(c.orangeTint, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 11.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(
                                        Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = c.orange,
                                        modifier = Modifier.padding(top = 1.dp).size(15.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Double order") }
                                            append(" — driver mengantar 2 pesanan. ETA di atas untuk stop berikutnya.")
                                        },
                                        color = c.orangeInk,
                                        fontFamily = GarpDisplay,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                    )
                                }
                            }

                            Spacer(Modifier.height(16.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderSoft))
                            Spacer(Modifier.height(14.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(c.surface2, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ScooterGlyph(color = c.slate, modifier = Modifier.size(19.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = selected.driverName ?: "Mencari driver…",
                                        color = c.ink,
                                        fontFamily = GarpDisplay,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    val meta = listOfNotNull(selected.driverVehicle, selected.driverPlate)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                    Text(
                                        text = meta.ifEmpty { if (selected.driverName != null) "Driver GrabFood" else "Menunggu driver" },
                                        color = c.muted,
                                        fontFamily = GarpDisplay,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                selected.driverRating?.let { rating ->
                                    Spacer(Modifier.width(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = c.sunflower,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = "%.1f".format(rating),
                                            color = c.slate,
                                            fontFamily = GarpDisplay,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(18.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val grabLink = selected.link
                                if (!grabLink.isNullOrBlank()) {
                                    GarpButton(
                                        text = "Buka di Grab",
                                        onClick = { openExternalUrl(context, grabLink) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .shadow(4.dp, RoundedCornerShape(14.dp), clip = false)
                                        .background(c.surface, RoundedCornerShape(14.dp))
                                        .border(1.dp, c.border, RoundedCornerShape(14.dp))
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { store.refreshOrder(selected.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = "Refresh data order",
                                        tint = c.ink,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Detail tiket →",
                                    color = c.greenDark,
                                    fontFamily = GarpDisplay,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { store.drawerOrderId = selected.id }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (active.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                SurfaceCard(
                    modifier = Modifier.widthIn(max = 340.dp),
                    shape = RoundedCornerShape(24.dp),
                    padding = PaddingValues(26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.size(56.dp).background(c.greenTint, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        ScooterGlyph(color = c.greenDark, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Belum ada order aktif",
                        color = c.ink,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        letterSpacing = (-0.3).sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Tempel share link GrabFood, nanti posisi driver-nya muncul di peta ini.",
                        color = c.muted,
                        fontFamily = GarpDisplay,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    GarpButton(
                        text = "Tempel link Grab",
                        onClick = { store.page = GarpPage.ADD },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun PagerArrow(left: Boolean, onClick: () -> Unit) {
    val c = LocalGarpColors.current
    Box(
        modifier = Modifier
            .size(26.dp)
            .background(c.surface, CircleShape)
            .border(1.dp, c.border, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(12.dp)) {
            val w = size.width
            val h = size.height
            val stroke = 1.8.dp.toPx()
            if (left) {
                drawLine(c.ink, Offset(w * 0.62f, h * 0.2f), Offset(w * 0.3f, h * 0.5f), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(c.ink, Offset(w * 0.3f, h * 0.5f), Offset(w * 0.62f, h * 0.8f), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            } else {
                drawLine(c.ink, Offset(w * 0.38f, h * 0.2f), Offset(w * 0.7f, h * 0.5f), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(c.ink, Offset(w * 0.7f, h * 0.5f), Offset(w * 0.38f, h * 0.8f), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun FitAllPill(onClick: () -> Unit) {
    val c = LocalGarpColors.current
    Row(
        modifier = Modifier
            .height(40.dp)
            .shadow(6.dp, RoundedCornerShape(999.dp), clip = false)
            .background(c.surface, RoundedCornerShape(999.dp))
            .border(1.dp, c.border, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpandGlyph(color = c.greenDark, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Lihat semua",
            color = c.ink,
            fontFamily = GarpDisplay,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun MapMarkersOverlay(map: MapLibreMap, cameraTick: Int, store: GarpStore) {
    val density = LocalDensity.current
    val halfW = with(density) { 80.dp.toPx() }
    val active = store.activeOrders
    val selected = store.selectedId?.let { store.orders[it] }?.takeIf { it.isActive }
    val projection: Projection = map.projection

    Box(Modifier.fillMaxSize().clipToBounds()) {
        val tick = cameraTick
        if (tick >= 0 && selected != null) {
            selected.pickupLat?.let { lat ->
                selected.pickupLng?.let { lng -> PoiMarker(projection, LatLng(lat, lng), true, density) }
            }
            selected.destLat?.let { lat ->
                selected.destLng?.let { lng -> PoiMarker(projection, LatLng(lat, lng), false, density) }
            }
        }
        val groups = LinkedHashMap<String, MutableList<GarpOrder>>()
        for (o in active) {
            if (o.driverLat == null || o.driverLng == null) continue
            val key = (o.driverPlate ?: o.driverName ?: "").trim().lowercase().ifEmpty { "order-${o.id}" }
            groups.getOrPut(key) { mutableListOf() }.add(o)
        }
        for ((driverKey, list) in groups) {
            val selInGroup = list.firstOrNull { it.id == store.selectedId }
            val anchor = selInGroup ?: list.first()
            val pos: PointF = try {
                projection.toScreenLocation(LatLng(anchor.driverLat!!, anchor.driverLng!!))
            } catch (_: Exception) {
                continue
            }
            key(driverKey) {
                DriverMarker(
                    orders = list,
                    anchor = anchor,
                    selected = selInGroup != null,
                    color = if (selInGroup != null) parseHexColor(SELECTED_COLOR) else parseHexColor(store.colorFor(anchor.id)),
                    pos = pos,
                    halfW = halfW,
                    density = density,
                    onClick = {
                        val sel = list.firstOrNull { it.id == store.selectedId }
                        val target = if (sel != null && list.size > 1) {
                            list[(list.indexOf(sel) + 1) % list.size]
                        } else {
                            sel ?: list.first()
                        }
                        store.selectedId = target.id
                    },
                )
            }
        }
    }
}

@Composable
private fun DriverMarker(
    orders: List<GarpOrder>,
    anchor: GarpOrder,
    selected: Boolean,
    color: Color,
    pos: PointF,
    halfW: Float,
    density: Density,
    onClick: () -> Unit,
) {
    val c = LocalGarpColors.current
    val pinSize = if (selected) 46.dp else 36.dp
    val halfPin = with(density) { (pinSize / 2).toPx() }
    val x = (pos.x - halfW).roundToInt()
    val y = (pos.y - halfPin).roundToInt()
    Box(
        modifier = Modifier.offset { IntOffset(x, y) }.width(160.dp).wrapContentHeight(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
            Box(contentAlignment = Alignment.Center) {
                if (selected) {
                    Box(
                        Modifier
                            .size(pinSize + 14.dp)
                            .background(Color(0x2900B14F), CircleShape),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(pinSize)
                        .shadow(8.dp, CircleShape, clip = false)
                        .background(color, CircleShape)
                        .border(3.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    ScooterGlyph(color = Color.White, modifier = Modifier.size(if (selected) 23.dp else 18.dp))
                    if (orders.size > 1) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 5.dp, y = (-5).dp)
                                .size(19.dp)
                                .background(Color.White, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = orders.size.toString(),
                                color = Color(0xFF161A1D),
                                fontFamily = GarpDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
            }
            if (selected) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .shadow(4.dp, RoundedCornerShape(999.dp), clip = false)
                        .background(c.surface, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${shortDriverName(anchor)} · ${GarpFormat.fmtEtaShortFor(anchor)}",
                        color = c.ink,
                        fontFamily = GarpDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun PoiMarker(
    projection: Projection,
    latLng: LatLng,
    isPickup: Boolean,
    density: Density,
) {
    val pos = try {
        projection.toScreenLocation(latLng)
    } catch (_: Exception) {
        return
    }
    val halfPin = with(density) { 15.dp.toPx() }
    Box(
        modifier = Modifier.offset { IntOffset((pos.x - halfPin).roundToInt(), (pos.y - halfPin).roundToInt()) },
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .shadow(6.dp, CircleShape, clip = false)
                .background(if (isPickup) Color(0xFF00804A) else Color(0xFF161A1D), CircleShape)
                .border(3.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPickup) Icons.Filled.ShoppingCart else Icons.Filled.Home,
                contentDescription = if (isPickup) "Resto" else "Tujuan",
                tint = Color.White,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

fun openExternalUrl(context: Context, url: String?) {
    if (url.isNullOrBlank()) return
    runCatching {
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        context.startActivity(intent)
    }
}

private fun dpToPx(context: Context, dp: Int): Int = (dp * context.resources.displayMetrics.density).toInt()

private fun fitPoints(map: MapLibreMap, context: Context, points: List<LatLng>, bottomDp: Int) {
    if (points.isEmpty()) return
    val builder = LatLngBounds.Builder()
    for (p in points) builder.include(p)
    val bounds = try {
        builder.build()
    } catch (_: Exception) {
        return
    }
    val dm = context.resources.displayMetrics
    val screenH = (dm.heightPixels / dm.density).toInt()
    val left = dpToPx(context, 44)
    val right = dpToPx(context, 44)
    val top = dpToPx(context, 96)
    val bottom = dpToPx(context, bottomDp.coerceAtMost((screenH * 0.58f).toInt()))
    val update = if (bounds.latitudeSpan < 0.0004 && bounds.longitudeSpan < 0.0004) {
        CameraUpdateFactory.newLatLngZoom(points.first(), 16.0)
    } else {
        CameraUpdateFactory.newLatLngBounds(bounds, left, top, right, bottom)
    }
    runCatching { map.animateCamera(update, 600) }
}

private fun fitOrder(map: MapLibreMap, context: Context, order: GarpOrder, bottomDp: Int) {
    val pts = mutableListOf<LatLng>()
    if (order.driverLat != null && order.driverLng != null) pts.add(LatLng(order.driverLat, order.driverLng))
    if (order.destLat != null && order.destLng != null) pts.add(LatLng(order.destLat, order.destLng))
    if (order.pickupLat != null && order.pickupLng != null) pts.add(LatLng(order.pickupLat, order.pickupLng))
    for ((lat, lng) in order.route) pts.add(LatLng(lat, lng))
    fitPoints(map, context, pts, bottomDp)
}

private fun fitAllActive(map: MapLibreMap, context: Context, orders: List<GarpOrder>, bottomDp: Int) {
    val pts = mutableListOf<LatLng>()
    for (o in orders) {
        if (o.driverLat != null && o.driverLng != null) pts.add(LatLng(o.driverLat, o.driverLng))
        if (o.destLat != null && o.destLng != null) pts.add(LatLng(o.destLat, o.destLng))
        if (o.pickupLat != null && o.pickupLng != null) pts.add(LatLng(o.pickupLat, o.pickupLng))
        for ((lat, lng) in o.route) pts.add(LatLng(lat, lng))
    }
    fitPoints(map, context, pts, bottomDp)
}

private fun applyMapPalette(style: Style, dark: Boolean) {
    val bg = if (dark) "#14181D" else "#F0F1F3"
    val water = if (dark) "#152C40" else "#C5DCF0"
    val waterway = if (dark) "#1B3850" else "#B3CFE8"
    val park = if (dark) "#17261C" else "#DCEBD3"
    val wood = if (dark) "#1A2B20" else "#D3E5C8"
    val residential = if (dark) "#171B21" else "#F1F2F4"
    val building = if (dark) "#20262E" else "#E4E6EA"
    val buildingOutline = if (dark) "#2A323C" else "#DADDE2"
    val roadMinor = if (dark) "#242A33" else "#FFFFFF"
    val roadPath = if (dark) "#222831" else "#FFFFFF"
    val roadCasing = if (dark) "#2E3641" else "#DCE0E6"
    val roadInner = if (dark) "#3A4350" else "#FFFFFF"
    val motorwayCasing = if (dark) "#3B4553" else "#D9DEE5"
    val motorwayInner = if (dark) "#4A5565" else "#FFFFFF"
    val label = if (dark) "#D7DEE7" else "#2A2F35"
    val labelHalo = if (dark) "#14181D" else "#FFFFFF"
    val roadLabel = if (dark) "#8C97A3" else "#6B737C"
    val waterLabel = if (dark) "#7FA8C9" else "#4F7BA6"
    val boundary = if (dark) "#333C47" else "#C6CCD4"

    (style.getLayer("background") as? BackgroundLayer)?.setProperties(backgroundColor(bg))
    (style.getLayer("water") as? FillLayer)?.setProperties(fillColor(water))
    (style.getLayer("waterway") as? LineLayer)?.setProperties(lineColor(waterway))
    for (id in listOf("park", "landuse_park")) {
        (style.getLayer(id) as? FillLayer)?.setProperties(fillColor(park))
    }
    (style.getLayer("landcover_wood") as? FillLayer)?.setProperties(fillColor(wood))
    (style.getLayer("landuse_residential") as? FillLayer)?.setProperties(fillColor(residential))
    (style.getLayer("building") as? FillLayer)?.setProperties(fillColor(building), fillOutlineColor(buildingOutline))
    (style.getLayer("highway_path") as? LineLayer)?.setProperties(lineColor(roadPath))
    (style.getLayer("highway_minor") as? LineLayer)?.setProperties(lineColor(roadMinor))
    (style.getLayer("highway_major_casing") as? LineLayer)?.setProperties(lineColor(roadCasing))
    (style.getLayer("highway_major_inner") as? LineLayer)?.setProperties(lineColor(roadInner))
    (style.getLayer("highway_major_subtle") as? LineLayer)?.setProperties(lineColor(roadCasing))
    (style.getLayer("highway_motorway_casing") as? LineLayer)?.setProperties(lineColor(motorwayCasing))
    (style.getLayer("highway_motorway_inner") as? LineLayer)?.setProperties(lineColor(motorwayInner))
    (style.getLayer("highway_motorway_subtle") as? LineLayer)?.setProperties(lineColor(motorwayCasing))
    (style.getLayer("tunnel_motorway_casing") as? LineLayer)?.setProperties(lineColor(motorwayCasing))
    (style.getLayer("tunnel_motorway_inner") as? LineLayer)?.setProperties(lineColor(motorwayInner))
    (style.getLayer("highway_motorway_bridge_casing") as? LineLayer)?.setProperties(lineColor(motorwayCasing))
    (style.getLayer("highway_motorway_bridge_inner") as? LineLayer)?.setProperties(lineColor(motorwayInner))

    val labelIds = listOf(
        "label_other", "label_village", "label_town", "label_city", "label_city_capital",
        "label_state", "label_country_1", "label_country_2", "label_country_3",
        "place_other", "place_suburb", "place_village", "place_town", "place_city",
        "place_city_large", "place_state", "place_country_other", "place_country_minor",
        "place_country_major",
    )
    for (id in labelIds) {
        (style.getLayer(id) as? SymbolLayer)?.setProperties(textColor(label), textHaloColor(labelHalo))
    }
    for (id in listOf("highway-name-path", "highway-name-minor", "highway-name-major", "highway_name_other", "highway_name_motorway")) {
        (style.getLayer(id) as? SymbolLayer)?.setProperties(textColor(roadLabel), textHaloColor(labelHalo))
    }
    for (id in listOf("water_name_line_label", "water_name_point_label", "waterway_line_label", "water_name")) {
        (style.getLayer(id) as? SymbolLayer)?.setProperties(textColor(waterLabel), textHaloColor(labelHalo))
    }
    (style.getLayer("airport") as? SymbolLayer)?.setProperties(textColor(roadLabel), textHaloColor(labelHalo))
    for (id in listOf("boundary_2", "boundary_3", "boundary_disputed", "boundary_state", "boundary_country_z0-4", "boundary_country_z5-")) {
        (style.getLayer(id) as? LineLayer)?.setProperties(lineColor(boundary))
    }
}

private fun setupRouteLayers(style: Style, dark: Boolean) {
    val empty = FeatureCollection.fromFeatures(emptyList<Feature>())
    val casing = if (dark) "#0E1216" else "#FFFFFF"
    val dash = if (dark) "#E6FFF0" else "#FFFFFF"
    if (style.getSource("routes-bg") == null) {
        style.addSource(GeoJsonSource("routes-bg", empty))
        style.addLayer(
            LineLayer("routes-bg-line", "routes-bg").withProperties(
                lineColor(Expression.get("color")),
                lineWidth(3.5f),
                lineOpacity(0.55f),
                lineDasharray(arrayOf(1.5f, 2.2f)),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getSource("routes-selected") == null) {
        style.addSource(GeoJsonSource("routes-selected", empty))
    }
    if (style.getLayer("routes-sel-casing") == null) {
        style.addLayer(
            LineLayer("routes-sel-casing", "routes-selected").withProperties(
                lineColor(casing),
                lineWidth(9.5f),
                lineOpacity(0.95f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer("routes-sel-line") == null) {
        style.addLayer(
            LineLayer("routes-sel-line", "routes-selected").withProperties(
                lineColor(Expression.get("color")),
                lineWidth(6f),
                lineOpacity(1f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer("routes-sel-dash") == null) {
        style.addLayer(
            LineLayer("routes-sel-dash", "routes-selected").withProperties(
                lineColor(dash),
                lineWidth(2.2f),
                lineOpacity(0.9f),
                lineDasharray(arrayOf(0f, 4f, 3f)),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    (style.getLayer("routes-sel-casing") as? LineLayer)?.setProperties(lineColor(casing))
    (style.getLayer("routes-sel-dash") as? LineLayer)?.setProperties(lineColor(dash))
}

private fun routePoints(order: GarpOrder): List<Point> {
    val pts = mutableListOf<Point>()
    if (order.route.size > 1) {
        for ((lat, lng) in order.route) pts.add(Point.fromLngLat(lng, lat))
    } else if (order.driverLat != null && order.driverLng != null && order.destLat != null && order.destLng != null) {
        pts.add(Point.fromLngLat(order.driverLng, order.driverLat))
        pts.add(Point.fromLngLat(order.destLng, order.destLat))
    }
    return pts
}

private fun buildRouteFeatures(order: GarpOrder, baseColor: String): List<Feature> {
    val pts = routePoints(order)
    if (pts.size < 2) return emptyList()
    val features = mutableListOf<Feature>()
    if (order.traffic.size == pts.size - 1) {
        var segStart = 0
        var cur = order.traffic[0]
        for (i in 1..order.traffic.size) {
            if (i == order.traffic.size || order.traffic[i] != cur) {
                val color = if (cur == 1) "#F38522" else baseColor
                val end = minOf(i + 1, pts.size)
                if (end - segStart >= 2) {
                    val f = Feature.fromGeometry(LineString.fromLngLats(pts.subList(segStart, end)))
                    f.addStringProperty("color", color)
                    features.add(f)
                }
                segStart = i
                if (i < order.traffic.size) cur = order.traffic[i]
            }
        }
        return features
    }
    val f = Feature.fromGeometry(LineString.fromLngLats(pts))
    f.addStringProperty("color", baseColor)
    features.add(f)
    return features
}

private fun updateRoutes(style: Style, store: GarpStore) {
    val bg = mutableListOf<Feature>()
    val sel = mutableListOf<Feature>()
    for (o in store.activeOrders) {
        val color = store.colorFor(o.id)
        if (o.id == store.selectedId) {
            sel.addAll(buildRouteFeatures(o, color))
        } else {
            val pts = routePoints(o)
            if (pts.size >= 2) {
                val f = Feature.fromGeometry(LineString.fromLngLats(pts))
                f.addStringProperty("color", color)
                bg.add(f)
            }
        }
    }
    (style.getSource("routes-bg") as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(bg))
    (style.getSource("routes-selected") as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(sel))
}
