package com.garp.tracker

import android.content.Context
import android.graphics.PointF
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ShoppingCart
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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

private const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/positron"
private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"

private val DASH_SEQUENCE: List<Array<Float>> = listOf(
    arrayOf(0f, 4f, 3f), arrayOf(0.5f, 4f, 2.5f), arrayOf(1f, 4f, 2f), arrayOf(1.5f, 4f, 1.5f),
    arrayOf(2f, 4f, 1f), arrayOf(2.5f, 4f, 0.5f), arrayOf(3f, 4f, 0f), arrayOf(0f, 0.5f, 3f, 3.5f),
    arrayOf(0f, 1f, 3f, 3f), arrayOf(0f, 1.5f, 3f, 2.5f), arrayOf(0f, 2f, 3f, 2f),
    arrayOf(0f, 2.5f, 3f, 1.5f), arrayOf(0f, 3f, 3f, 1f), arrayOf(0f, 3.5f, 3f, 0.5f),
)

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
    var sheetCollapsed by remember { mutableStateOf(true) }
    var dragPx by remember { mutableFloatStateOf(0f) }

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

    LaunchedEffect(map, store.darkTheme) {
        val m = map ?: return@LaunchedEffect
        val dark = store.darkTheme
        styleReady = false
        val url = if (dark) STYLE_DARK else STYLE_LIGHT
        m.setStyle(Style.Builder().fromUri(url)) { loaded ->
            applyMapPalette(loaded, dark)
            setupRouteLayers(loaded, dark)
            updateRoutes(loaded, store)
            style = loaded
            styleReady = true
            if (!initialFitDone && store.activeOrders.isNotEmpty()) {
                fitAllActive(m, context, store.activeOrders, if (sheetCollapsed) 140 else 330)
                initialFitDone = true
            }
        }
    }

    LaunchedEffect(store.orders, store.selectedId, styleReady, store.darkTheme) {
        val s = style ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        updateRoutes(s, store)
    }

    LaunchedEffect(styleReady, store.orders) {
        if (!initialFitDone && styleReady && store.activeOrders.isNotEmpty()) {
            map?.let { fitAllActive(it, context, store.activeOrders, if (sheetCollapsed) 140 else 330) }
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
        delay(if (sheetCollapsed) 90 else 280)
        fitOrder(m, context, order, if (sheetCollapsed) 140 else 330)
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

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (o in active) {
                    key(o.id) {
                        val selectedChip = o.id == store.selectedId
                        val chipColor = parseHexColor(store.colorFor(o.id))
                        OrderChip(
                            order = o,
                            selected = selectedChip,
                            color = chipColor,
                            tick = tick,
                            onClick = {
                                store.selectedId = o.id
                                map?.let { fitOrder(it, context, o, if (sheetCollapsed) 140 else 330) }
                            },
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (active.isNotEmpty()) {
                    ShadowBox(
                        modifier = Modifier.size(34.dp),
                        bg = c.card,
                        border = c.ink,
                        shadow = c.ink,
                        offset = 2.dp,
                        radius = 5.dp,
                        contentPadding = PaddingValues(0.dp),
                        onClick = { map?.let { fitAllActive(it, context, store.activeOrders, if (sheetCollapsed) 140 else 330) } },
                    ) {
                        ExpandGlyph(color = c.ink, modifier = Modifier.size(16.dp))
                    }
                }
                ThemeToggleButton(onClick = { store.toggleTheme() })
            }
        }

        if (selected != null) {
            val color = parseHexColor(store.colorFor(selected.id))
            val maxUp = with(density) { 170.dp.toPx() }
            val maxDown = with(density) { 200.dp.toPx() }
            val threshold = with(density) { 36.dp.toPx() }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(8.dp)
                    .offset { IntOffset(0, dragPx.roundToInt()) },
            ) {
                ShadowBox(
                    modifier = Modifier.fillMaxWidth(),
                    bg = c.card,
                    border = c.ink,
                    shadow = c.ink,
                    offset = 3.dp,
                    radius = 8.dp,
                    contentPadding = PaddingValues(0.dp),
                    contentAlignment = Alignment.TopStart,
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Box(Modifier.fillMaxWidth().height(6.dp).background(color))
                        Box(Modifier.fillMaxWidth().height(1.5.dp).background(c.ink))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(18.dp)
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
                            Box(Modifier.width(44.dp).height(4.dp).background(c.ink.copy(alpha = 0.32f), RoundedCornerShape(2.dp)))
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 10.dp, bottom = 10.dp)
                                .clickable { sheetCollapsed = !sheetCollapsed },
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier.size(42.dp).background(c.paper2, RoundedCornerShape(5.dp)).border(1.5.dp, c.ink, RoundedCornerShape(5.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                ScooterGlyph(color = c.ink, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(7.dp).background(color, RoundedCornerShape(2.dp)))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = (selected.bookingCode ?: selected.shortCode ?: selected.id).uppercase(),
                                        color = c.ink3,
                                        fontFamily = GarpMono,
                                        fontSize = 8.5.sp,
                                        letterSpacing = 0.7.sp,
                                        maxLines = 1,
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = selected.merchant ?: "Menunggu data merchant…",
                                    color = c.ink,
                                    fontFamily = GarpDisplay,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = listOfNotNull(selected.driverName, selected.driverPlate).joinToString(" · ").ifEmpty { "Mencari driver…" },
                                    color = c.ink2,
                                    fontFamily = GarpDisplay,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = GarpFormat.fmtEtaFor(selected),
                                        color = c.ink,
                                        fontFamily = GarpMono,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 19.sp,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier.size(26.dp).border(1.5.dp, c.ink, RoundedCornerShape(4.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CollapseChevron(expanded = !sheetCollapsed, color = c.ink)
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                StatusStamp(selected.status)
                            }
                        }

                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                            val fraction = (selected.progress.coerceIn(0, 100)) / 100f
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .background(c.paper2, RoundedCornerShape(3.dp))
                                    .border(1.5.dp, c.ink, RoundedCornerShape(3.dp))
                                    .padding(1.25.dp),
                            ) {
                                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(color, RoundedCornerShape(2.dp)))
                            }
                            val etaRem = GarpFormat.etaRemaining(selected) ?: 0
                            if (selected.multiStop && etaRem > 0) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "DOUBLE ORDER · ETA KE STOP BERIKUTNYA",
                                    color = c.amber,
                                    fontFamily = GarpMono,
                                    fontSize = 8.5.sp,
                                    letterSpacing = 0.5.sp,
                                )
                            }
                            Spacer(Modifier.height(11.dp))
                        }

                        if (!sheetCollapsed) {
                            DashedLine(color = c.line2, modifier = Modifier.padding(horizontal = 14.dp))
                            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                selected.statusMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(c.paper2)
                                            .border(1.5.dp, c.ink.copy(alpha = 0f))
                                            .padding(7.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.width(3.dp).height(16.dp).background(color))
                                            Spacer(Modifier.width(8.dp))
                                            Text(msg, color = c.ink2, fontFamily = GarpMono, fontSize = 10.sp, lineHeight = 15.sp)
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }

                                Row(Modifier.fillMaxWidth()) {
                                    InfoCell("Driver", selected.driverName?.let { n -> n + (selected.driverRating?.let { " ★ ${"%.1f".format(it)}" } ?: "") } ?: "Mencari driver…", Modifier.weight(1f))
                                    Spacer(Modifier.width(12.dp))
                                    InfoCell("Kendaraan", selected.driverVehicle ?: "—", Modifier.weight(1f))
                                }
                                Spacer(Modifier.height(9.dp))
                                Row(Modifier.fillMaxWidth()) {
                                    InfoCell("Plat nomor", selected.driverPlate ?: "—", Modifier.weight(1f), mono = true)
                                    Spacer(Modifier.width(12.dp))
                                    InfoCell("Masuk (WIB)", GarpFormat.wibTime(selected.createdAt), Modifier.weight(1f), mono = true)
                                }
                                Spacer(Modifier.height(9.dp))
                                InfoCell("Tujuan", selected.destText ?: "—", Modifier.fillMaxWidth())
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    GarpButton("Refresh", { store.refreshOrder(selected.id) }, primary = false, small = true)
                                    Spacer(Modifier.width(6.dp))
                                    val grabLink = selected.link
                                    if (!grabLink.isNullOrBlank()) {
                                        GarpButton("Buka Grab", { openExternalUrl(context, grabLink) }, primary = false, small = true)
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    GarpButton("Detail tiket →", { store.drawerOrderId = selected.id }, ghost = true, small = true)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (active.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                ShadowBox(
                    modifier = Modifier.widthIn(max = 330.dp).graphicsLayer { rotationZ = -0.7f },
                    bg = c.card,
                    border = c.ink,
                    shadow = c.ink,
                    offset = 5.dp,
                    radius = 8.dp,
                    contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 20.dp),
                    contentAlignment = Alignment.TopStart,
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Box(
                            Modifier
                                .offset(x = (-4).dp, y = (-10).dp)
                                .width(52.dp)
                                .height(18.dp)
                                .rotate(-3f)
                                .background(c.amberSoft, RoundedCornerShape(1.dp))
                                .border(1.5.dp, c.ink, RoundedCornerShape(1.dp)),
                        )
                        Kicker("KOSONG")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Belum ada tiket\ndi papan.",
                            color = c.ink,
                            fontFamily = GarpDisplay,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 27.sp,
                            lineHeight = 27.sp,
                            letterSpacing = (-0.6).sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Tempel share link dari GrabFood, nanti posisi driver-nya nongol di peta ini — live tiap beberapa detik.",
                            color = c.ink2,
                            fontFamily = GarpDisplay,
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(14.dp))
                        GarpButton("Tempel link Grab", { store.page = GarpPage.ADD }, trailing = "→")
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoCell(label: String, value: String, modifier: Modifier = Modifier, mono: Boolean = false) {
    val c = LocalGarpColors.current
    Column(modifier) {
        Text(
            text = label.uppercase(),
            color = c.ink3,
            fontFamily = GarpMono,
            fontSize = 8.sp,
            letterSpacing = 0.9.sp,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            color = c.ink,
            fontFamily = if (mono) GarpMono else GarpDisplay,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CollapseChevron(expanded: Boolean, color: Color) {
    Canvas(Modifier.size(14.dp).rotate(if (expanded) 180f else 0f)) {
        val stroke = 2.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(color, Offset(w * 0.2f, h * 0.62f), Offset(w * 0.5f, h * 0.32f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.5f, h * 0.32f), Offset(w * 0.8f, h * 0.62f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
private fun ExpandGlyph(color: Color, modifier: Modifier = Modifier) {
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
private fun ScooterGlyph(color: Color, modifier: Modifier = Modifier) {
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
private fun OrderChip(order: GarpOrder, selected: Boolean, color: Color, tick: Int, onClick: () -> Unit) {
    val c = LocalGarpColors.current
    val bg = if (selected) c.ink else c.card
    val fg = if (selected) c.paper else c.ink
    val shadow = if (selected) color else c.ink
    ShadowBox(
        bg = bg,
        border = c.ink,
        shadow = shadow,
        offset = 2.dp,
        radius = 5.dp,
        contentPadding = PaddingValues(start = 9.dp, end = 9.dp, top = 7.dp, bottom = 7.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(14.dp).background(color, RoundedCornerShape(1.dp)))
            Spacer(Modifier.width(6.dp))
            Text(
                text = order.merchant ?: "Pesanan Grab",
                color = fg,
                fontFamily = GarpDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 118.dp),
            )
            if (order.multiStop) {
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "2×",
                    color = fg.copy(alpha = 0.8f),
                    fontFamily = GarpMono,
                    fontSize = 8.5.sp,
                    modifier = Modifier
                        .border(1.5.dp, fg.copy(alpha = 0.8f), RoundedCornerShape(3.dp))
                        .padding(horizontal = 3.dp, vertical = 1.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = GarpFormat.fmtEtaShortFor(order),
                color = if (selected) c.paper else c.ink2,
                fontFamily = GarpMono,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                maxLines = 1,
            )
        }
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
            val selColor = parseHexColor(store.colorFor(selected.id))
            selected.pickupLat?.let { lat ->
                selected.pickupLng?.let { lng -> PoiMarker(projection, LatLng(lat, lng), selColor, true, density) }
            }
            selected.destLat?.let { lat ->
                selected.destLng?.let { lng -> PoiMarker(projection, LatLng(lat, lng), selColor, false, density) }
            }
        }
        for (o in active) {
            val lat = o.driverLat ?: continue
            val lng = o.driverLng ?: continue
            val pos: PointF = try {
                projection.toScreenLocation(LatLng(lat, lng))
            } catch (_: Exception) {
                continue
            }
            key(o.id) {
                DriverMarker(
                    order = o,
                    color = parseHexColor(store.colorFor(o.id)),
                    selected = o.id == store.selectedId,
                    pos = pos,
                    halfW = halfW,
                    density = density,
                    onClick = { store.selectedId = o.id },
                )
            }
        }
    }
}

@Composable
private fun DriverMarker(
    order: GarpOrder,
    color: Color,
    selected: Boolean,
    pos: PointF,
    halfW: Float,
    density: Density,
    onClick: () -> Unit,
) {
    val c = LocalGarpColors.current
    val pinSize = if (selected) 42.dp else 36.dp
    val halfPin = with(density) { (if (selected) 21.dp else 18.dp).toPx() }
    val x = (pos.x - halfW).roundToInt()
    val y = (pos.y - halfPin).roundToInt()
    Box(
        modifier = Modifier.offset { IntOffset(x, y) }.width(160.dp).wrapContentHeight(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
            Box(contentAlignment = Alignment.Center) {
                if (selected) {
                    val transition = rememberInfiniteTransition(label = "pin-pulse")
                    val scale by transition.animateFloat(
                        initialValue = 0.85f,
                        targetValue = 1.28f,
                        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 1800, easing = LinearEasing), repeatMode = RepeatMode.Restart),
                        label = "pin-scale",
                    )
                    val pulseAlpha by transition.animateFloat(
                        initialValue = 0.85f,
                        targetValue = 0f,
                        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 1800, easing = LinearEasing), repeatMode = RepeatMode.Restart),
                        label = "pin-alpha",
                    )
                    Box(
                        modifier = Modifier
                            .size(pinSize + 14.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                alpha = pulseAlpha
                            }
                            .border(2.dp, color, RoundedCornerShape(11.dp)),
                    )
                }
                ShadowBox(
                    modifier = Modifier.size(pinSize),
                    bg = color,
                    border = c.ink,
                    shadow = c.ink,
                    offset = 2.dp,
                    radius = if (selected) 8.dp else 7.dp,
                    borderWidth = 2.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    ScooterGlyph(color = Color(0xFFFFF8EC), modifier = Modifier.size(if (selected) 22.dp else 19.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .widthIn(max = 150.dp)
                    .background(c.ink, RoundedCornerShape(3.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = order.merchant ?: "Driver",
                    color = c.paper,
                    fontFamily = GarpMono,
                    fontSize = 8.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PoiMarker(
    projection: Projection,
    latLng: LatLng,
    color: Color,
    isPickup: Boolean,
    density: Density,
) {
    val c = LocalGarpColors.current
    val pos = try {
        projection.toScreenLocation(latLng)
    } catch (_: Exception) {
        return
    }
    val halfPin = with(density) { 14.dp.toPx() }
    Box(
        modifier = Modifier.offset { IntOffset((pos.x - halfPin).roundToInt(), (pos.y - halfPin).roundToInt()) },
    ) {
        ShadowBox(
            modifier = Modifier.size(28.dp),
            bg = c.card,
            border = c.ink,
            shadow = c.ink,
            offset = 2.dp,
            radius = 6.dp,
            borderWidth = 2.dp,
            contentPadding = PaddingValues(0.dp),
        ) {
            if (isPickup) {
                Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            } else {
                Icon(Icons.Filled.Home, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            }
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
    val left = dpToPx(context, 80)
    val right = dpToPx(context, 80)
    val top = dpToPx(context, 92)
    val bottom = dpToPx(context, bottomDp)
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
        for ((lat, lng) in o.route) pts.add(LatLng(lat, lng))
    }
    fitPoints(map, context, pts, bottomDp)
}

private fun applyMapPalette(style: Style, dark: Boolean) {
    val bg = if (dark) "#12100C" else "#EFE8D8"
    val water = if (dark) "#162628" else "#C9D8D3"
    val waterway = if (dark) "#1B2F31" else "#B7CAC5"
    val park = if (dark) "#1A2118" else "#DFE4CF"
    val wood = if (dark) "#1C231A" else "#D8DFC8"
    val residential = if (dark) "#17140F" else "#EAE2D0"
    val building = if (dark) "#1E1A13" else "#E3D9C4"
    val buildingOutline = if (dark) "#2A241B" else "#D5C9B0"
    val roadMinor = if (dark) "#262119" else "#E8DFCC"
    val roadPath = if (dark) "#221E17" else "#E3D8C2"
    val roadCasing = if (dark) "#2F2920" else "#CFC3AB"
    val roadInner = if (dark) "#3A3328" else "#FCF8EE"
    val motorwayCasing = if (dark) "#3B3429" else "#C9BCA2"
    val motorwayInner = if (dark) "#463D2F" else "#FCF8EE"
    val label = if (dark) "#D8CEBB" else "#2B251C"
    val labelHalo = if (dark) "#12100C" else "#F4EEE1"
    val roadLabel = if (dark) "#9A8D78" else "#6E6250"
    val waterLabel = if (dark) "#7FA6A0" else "#4E6A66"
    val boundary = if (dark) "#3A342A" else "#B9AC94"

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
    if (style.getSource("routes-bg") == null) {
        style.addSource(GeoJsonSource("routes-bg", empty))
        style.addLayer(
            LineLayer("routes-bg-line", "routes-bg").withProperties(
                lineColor(Expression.get("color")),
                lineWidth(3.5f),
                lineOpacity(0.4f),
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
                lineColor(if (dark) "#15120E" else "#FBF7EC"),
                lineWidth(8.5f),
                lineOpacity(0.85f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer("routes-sel-line") == null) {
        style.addLayer(
            LineLayer("routes-sel-line", "routes-selected").withProperties(
                lineColor(Expression.get("color")),
                lineWidth(5f),
                lineOpacity(0.96f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer("routes-sel-dash") == null) {
        style.addLayer(
            LineLayer("routes-sel-dash", "routes-selected").withProperties(
                lineColor(if (dark) "#F3EAD8" else "#FBF7EC"),
                lineWidth(2.2f),
                lineOpacity(0.9f),
                lineDasharray(arrayOf(0f, 4f, 3f)),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    (style.getLayer("routes-sel-casing") as? LineLayer)?.setProperties(lineColor(if (dark) "#15120E" else "#FBF7EC"))
    (style.getLayer("routes-sel-dash") as? LineLayer)?.setProperties(lineColor(if (dark) "#F3EAD8" else "#FBF7EC"))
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
                val color = if (cur == 1) "#C9860A" else baseColor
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
