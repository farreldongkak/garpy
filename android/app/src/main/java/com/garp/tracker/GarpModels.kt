package com.garp.tracker

import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class GarpPage(val label: String) {
    MAP("Peta"),
    ORDERS("Pesanan"),
    ANALYTICS("Rapor"),
    ADD("Tempel"),
}

enum class ConnState { CONNECTING, CONNECTED, OFFLINE }

data class GarpEvent(
    val id: Long,
    val ts: String,
    val kind: String,
    val text: String,
)

data class GarpOrder(
    val id: String,
    val shareId: String?,
    val shortCode: String?,
    val bookingCode: String?,
    val merchant: String?,
    val status: String,
    val statusMessage: String?,
    val etaSeconds: Int?,
    val initialEtaSeconds: Int?,
    val progress: Int,
    val driverName: String?,
    val driverVehicle: String?,
    val driverPlate: String?,
    val driverRating: Double?,
    val driverPhoto: String?,
    val driverLat: Double?,
    val driverLng: Double?,
    val pickupLat: Double?,
    val pickupLng: Double?,
    val destLat: Double?,
    val destLng: Double?,
    val destText: String?,
    val route: List<Pair<Double, Double>>,
    val traffic: List<Int>,
    val multiStop: Boolean,
    val link: String?,
    val totalPrice: Long?,
    val createdAt: String?,
    val updatedAt: String?,
    val completeTime: String?,
    val events: List<GarpEvent>,
    val receivedAt: Long,
) {
    val isActive: Boolean get() = status in ACTIVE_STATUSES
}

data class MerchantCount(val name: String, val count: Int)

data class GarpStats(
    val total: Int,
    val active: Int,
    val completed: Int,
    val cancelled: Int,
    val value: Long,
    val daily: Map<String, Int>,
    val topMerchants: List<MerchantCount>,
    val avgEtaSeconds: Int?,
    val today: String?,
    val todayCount: Int,
    val statusBreakdown: Map<String, Int>,
)

data class DayPoint(val key: String, val label: String, val count: Int)

data class ConfirmRequest(
    val orderId: String,
    val title: String,
    val body: String,
    val okLabel: String,
)

data class ToastMessage(val id: Long, val text: String, val error: Boolean = false)

val ACTIVE_STATUSES = setOf("prepare", "allocated", "ontheway")
val COMPLETED_STATUSES = setOf("completed", "delivered")
val CANCELLED_STATUSES = setOf("cancelled", "expired")

val SELECTED_COLOR = "#00B14F"

val ORDER_COLORS = listOf(
    "#2F6FED", // Blue
    "#F38522", // Orange
    "#7C3AED", // Violet
    "#EE6352", // Coral
    "#0E9AA7", // Teal
)

fun statusLabel(status: String): String = when (status) {
    "prepare" -> "Disiapkan"
    "allocated" -> "Ke resto"
    "ontheway" -> "Melaju"
    "completed" -> "Selesai"
    "delivered" -> "Tiba"
    "cancelled" -> "Batal"
    "expired" -> "Kedaluwarsa"
    else -> status
}

fun normalizeServerUrl(raw: String): String {
    var s = raw.trim().trimEnd('/')
    if (s.isNotEmpty() && !s.startsWith("http://") && !s.startsWith("https://")) {
        s = "https://$s"
    }
    return s
}

private val URL_REGEX = Regex("""https?://[^\s<>"']+""")
private const val TRAILING_JUNK = ").,!'\"”’]"
private val GRAB_PREVIEW_REGEX = Regex(
    """https://(?:app\.grab\.com/(?:s/[A-Za-z0-9_-]+|open\?[^\s<>()]+)|sharelocation\.grab\.com/o/[A-Za-z0-9]+)""",
    RegexOption.IGNORE_CASE,
)

fun extractGrabUrl(text: String?): String? {
    if (text.isNullOrBlank()) return null
    return URL_REGEX.find(text)?.value?.trimEnd(*TRAILING_JUNK.toCharArray())?.takeIf { url ->
        url.contains("app.grab.com") || url.contains("sharelocation.grab.com")
    }
}

fun detectGrabUrls(text: String): List<String> {
    if (text.isBlank()) return emptyList()
    return GRAB_PREVIEW_REGEX.findAll(text)
        .map { it.value.trimEnd(*TRAILING_JUNK.toCharArray()) }
        .distinct()
        .toList()
}

private fun JSONObject.strOrNull(key: String): String? {
    if (!has(key) || isNull(key)) return null
    val v = optString(key)
    return v.takeIf { it.isNotEmpty() && it != "null" }
}

private fun JSONObject.intOrNull(key: String): Int? {
    if (!has(key) || isNull(key)) return null
    return try { optInt(key) } catch (_: Exception) { null }
}

private fun JSONObject.longOrNull(key: String): Long? {
    if (!has(key) || isNull(key)) return null
    return try { optLong(key) } catch (_: Exception) { null }
}

private fun JSONObject.doubleOrNull(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    val v = optDouble(key)
    return if (v.isNaN() || v.isInfinite()) null else v
}

fun parseOrder(o: JSONObject, prev: GarpOrder? = null): GarpOrder {
    val eta = o.intOrNull("eta_seconds")
    val receivedAt = if (prev != null && prev.etaSeconds == eta && prev.receivedAt > 0L) prev.receivedAt else System.currentTimeMillis()

    val route = mutableListOf<Pair<Double, Double>>()
    o.optJSONArray("route")?.let { arr ->
        for (i in 0 until arr.length()) {
            val p = arr.optJSONArray(i) ?: continue
            if (p.length() >= 2) route.add(p.optDouble(0) to p.optDouble(1))
        }
    }

    val traffic = o.optJSONArray("traffic")?.let { arr ->
        (0 until arr.length()).map { arr.optInt(it) }
    } ?: emptyList()

    val events = o.optJSONArray("events")?.let { arr ->
        (0 until arr.length()).mapNotNull { i ->
            val e = arr.optJSONObject(i) ?: return@mapNotNull null
            GarpEvent(
                id = e.optLong("id"),
                ts = e.strOrNull("ts") ?: "",
                kind = e.strOrNull("kind") ?: "status",
                text = e.strOrNull("text") ?: "",
            )
        }
    } ?: emptyList()

    return GarpOrder(
        id = o.strOrNull("id") ?: "",
        shareId = o.strOrNull("share_id"),
        shortCode = o.strOrNull("short_code"),
        bookingCode = o.strOrNull("booking_code"),
        merchant = o.strOrNull("merchant"),
        status = o.strOrNull("status") ?: "prepare",
        statusMessage = o.strOrNull("status_message"),
        etaSeconds = eta,
        initialEtaSeconds = o.intOrNull("initial_eta_seconds"),
        progress = o.optInt("progress", 0).coerceIn(0, 100),
        driverName = o.strOrNull("driver_name"),
        driverVehicle = o.strOrNull("driver_vehicle"),
        driverPlate = o.strOrNull("driver_plate"),
        driverRating = o.doubleOrNull("driver_rating"),
        driverPhoto = o.strOrNull("driver_photo"),
        driverLat = o.doubleOrNull("driver_lat"),
        driverLng = o.doubleOrNull("driver_lng"),
        pickupLat = o.doubleOrNull("pickup_lat"),
        pickupLng = o.doubleOrNull("pickup_lng"),
        destLat = o.doubleOrNull("dest_lat"),
        destLng = o.doubleOrNull("dest_lng"),
        destText = o.strOrNull("dest_text"),
        route = route,
        traffic = traffic,
        multiStop = o.optBoolean("multi_stop", false),
        link = o.strOrNull("link"),
        totalPrice = o.longOrNull("total_price"),
        createdAt = o.strOrNull("created_at"),
        updatedAt = o.strOrNull("updated_at"),
        completeTime = o.strOrNull("complete_time"),
        events = events,
        receivedAt = receivedAt,
    )
}

fun parseOrders(arr: JSONArray, prev: Map<String, GarpOrder>): List<GarpOrder> {
    val out = ArrayList<GarpOrder>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.optString("id")
        if (id.isNotEmpty()) out.add(parseOrder(o, prev[id]))
    }
    return out
}

fun parseStats(o: JSONObject): GarpStats {
    val daily = mutableMapOf<String, Int>()
    o.optJSONObject("daily")?.let { d ->
        val keys = d.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            daily[k] = d.optInt(k)
        }
    }
    val top = mutableListOf<MerchantCount>()
    o.optJSONArray("top_merchants")?.let { arr ->
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            top.add(MerchantCount(m.strOrNull("name") ?: "—", m.optInt("count")))
        }
    }
    val breakdown = mutableMapOf<String, Int>()
    o.optJSONObject("status_breakdown")?.let { b ->
        val keys = b.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            breakdown[k] = b.optInt(k)
        }
    }
    return GarpStats(
        total = o.optInt("total"),
        active = o.optInt("active"),
        completed = o.optInt("completed"),
        cancelled = o.optInt("cancelled"),
        value = o.optLong("value"),
        daily = daily,
        topMerchants = top,
        avgEtaSeconds = o.intOrNull("avg_eta_seconds"),
        today = o.strOrNull("today"),
        todayCount = o.optInt("today_count"),
        statusBreakdown = breakdown,
    )
}

object GarpFormat {
    private val WIB: ZoneId = ZoneId.of("Asia/Jakarta")
    private val LOCALE_ID = Locale("id", "ID")
    private val timeFmt = DateTimeFormatter.ofPattern("HH.mm", LOCALE_ID).withZone(WIB)
    private val dateTimeFmt = DateTimeFormatter.ofPattern("dd MMM, HH.mm", LOCALE_ID).withZone(WIB)
    private val clockFmt = DateTimeFormatter.ofPattern("HH.mm.ss", LOCALE_ID).withZone(WIB)
    private val fullDateFmt = DateTimeFormatter.ofPattern("EEEE, d MMMM", LOCALE_ID)
    private val dayKeyFmt = DateTimeFormatter.ISO_LOCAL_DATE
    private val shortDayFmt = DateTimeFormatter.ofPattern("d MMM", LOCALE_ID)

    private fun parseInstant(iso: String?): Instant? {
        if (iso.isNullOrBlank()) return null
        return try {
            Instant.parse(iso)
        } catch (_: Exception) {
            try { OffsetDateTime.parse(iso).toInstant() } catch (_: Exception) { null }
        }
    }

    fun wibTime(iso: String?): String = parseInstant(iso)?.let { timeFmt.format(it) + " WIB" } ?: "—"
    fun wibDateTime(iso: String?): String = parseInstant(iso)?.let { dateTimeFmt.format(it) } ?: "—"
    fun wibClockNow(): String = clockFmt.format(Instant.now())
    fun wibFullDate(ymd: String?): String = try {
        ymd?.let { LocalDate.parse(it).format(fullDateFmt) } ?: "Hari ini (WIB)"
    } catch (_: Exception) {
        "Hari ini (WIB)"
    }

    fun buildLastNDays(daily: Map<String, Int>, days: Int): List<DayPoint> {
        val out = ArrayList<DayPoint>(days)
        val today = LocalDate.now(WIB)
        for (i in days - 1 downTo 0) {
            val d = today.minusDays(i.toLong())
            val key = d.format(dayKeyFmt)
            out.add(DayPoint(key, d.format(shortDayFmt), daily[key] ?: 0))
        }
        return out
    }

    fun rupiah(value: Long): String = "Rp " + NumberFormat.getNumberInstance(LOCALE_ID).format(value)

    fun fmtEta(sec: Int?): String {
        if (sec == null) return "—"
        if (sec <= 0) return "Tiba"
        if (sec < 60) return "$sec dtk"
        return "${Math.round(sec / 60.0)} mnt"
    }

    fun fmtEtaShort(sec: Int?): String {
        if (sec == null) return "—"
        if (sec <= 0) return "Tiba"
        if (sec < 60) return "${sec}d"
        return "${Math.round(sec / 60.0)}m"
    }

    fun etaRemaining(order: GarpOrder): Int? {
        val eta = order.etaSeconds ?: return null
        val elapsed = ((System.currentTimeMillis() - order.receivedAt).coerceAtLeast(0L)) / 1000.0
        return (eta - elapsed).coerceAtLeast(0.0).toInt()
    }

    fun fmtEtaFor(order: GarpOrder): String = fmtEta(etaRemaining(order))
    fun fmtEtaShortFor(order: GarpOrder): String = fmtEtaShort(etaRemaining(order))

    fun arrivalClock(remainingSeconds: Int): String = timeFmt.format(Instant.now().plusSeconds(remainingSeconds.toLong()))
}
