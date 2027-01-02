package com.garp.tracker

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class GarpStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("garp_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val apiClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val sseClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    var serverUrl by mutableStateOf(prefs.getString("server_url", "") ?: "")
        private set
    var darkTheme by mutableStateOf(
        prefs.getString("theme", null)?.let { it == "dark" }
            ?: ((appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)
    )
        private set
    var page by mutableStateOf(GarpPage.MAP)
    var orders by mutableStateOf<Map<String, GarpOrder>>(emptyMap())
        private set
    var stats by mutableStateOf<GarpStats?>(null)
        private set
    var selectedId by mutableStateOf<String?>(null)
    var connection by mutableStateOf(ConnState.CONNECTING)
        private set
    var toast by mutableStateOf<ToastMessage?>(null)
        private set
    var drawerOrderId by mutableStateOf<String?>(null)
    var confirm by mutableStateOf<ConfirmRequest?>(null)
    var showSettings by mutableStateOf(false)
    var addBusy by mutableStateOf(false)
        private set
    var addFeedback by mutableStateOf<String?>(null)
        private set
    var addFeedbackError by mutableStateOf(false)
        private set

    private var sseJob: Job? = null
    private var sseCall: Call? = null
    private var pendingShare: String? = null
    private var toastSeq = 0L
    private var started = false

    val sortedOrders: List<GarpOrder>
        get() = orders.values.sortedByDescending { it.createdAt ?: "" }

    val activeOrders: List<GarpOrder>
        get() = sortedOrders.filter { it.isActive }

    fun colorFor(id: String): String {
        if (id == selectedId) return SELECTED_COLOR
        val idx = activeOrders.filter { it.id != selectedId }.indexOfFirst { it.id == id }
        if (idx >= 0) return ORDER_COLORS[idx % ORDER_COLORS.size]
        var hash = 0
        for (ch in id) hash = (hash * 31 + ch.code) and 0x7fffffff
        return ORDER_COLORS[hash % ORDER_COLORS.size]
    }

    fun cycleSelection(step: Int) {
        val actives = activeOrders
        if (actives.size < 2) return
        val idx = actives.indexOfFirst { it.id == selectedId }
        val next = ((idx + step) % actives.size + actives.size) % actives.size
        selectedId = actives[next].id
    }

    fun start() {
        if (started) return
        started = true
        if (serverUrl.isNotBlank()) startStream()
    }

    fun stop() {
        started = false
        sseJob?.cancel()
        sseJob = null
        sseCall?.cancel()
        sseCall = null
        scope.cancel()
    }

    fun toggleTheme() {
        darkTheme = !darkTheme
        prefs.edit().putString("theme", if (darkTheme) "dark" else "light").apply()
    }

    fun updateServerUrl(raw: String) {
        val normalized = normalizeServerUrl(raw)
        if (normalized == serverUrl) {
            showSettings = false
            return
        }
        serverUrl = normalized
        prefs.edit().putString("server_url", normalized).apply()
        orders = emptyMap()
        stats = null
        selectedId = null
        connection = ConnState.CONNECTING
        showSettings = false
        if (normalized.isNotBlank()) {
            startStream()
            val pending = pendingShare
            if (pending != null) {
                pendingShare = null
                addOrderFromText(pending, fromShare = true)
            }
        }
    }

    fun showToast(text: String, error: Boolean = false) {
        toast = ToastMessage(++toastSeq, text, error)
    }

    fun clearToast(id: Long) {
        if (toast?.id == id) toast = null
    }

    fun clearAddFeedback() {
        addFeedback = null
        addFeedbackError = false
    }

    fun consumeSharedText(text: String) {
        val trimmed = text.trim()
        if (extractGrabUrl(trimmed) == null) {
            showToast("Teks share nggak berisi link Grab", error = true)
            return
        }
        if (serverUrl.isBlank()) {
            pendingShare = trimmed
            showSettings = true
            return
        }
        addOrderFromText(trimmed, fromShare = true)
    }

    fun addOrderFromText(raw: String, fromShare: Boolean = false) {
        val input = raw.trim()
        if (input.isEmpty()) return
        val base = serverUrl
        if (base.isBlank()) {
            if (fromShare) pendingShare = input
            showSettings = true
            return
        }
        if (addBusy) return
        addBusy = true
        addFeedback = null
        addFeedbackError = false
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    httpSend("POST", "$base/api/orders", JSONObject().put("link", input))
                }
                val obj = JSONObject(text)
                val created = mutableListOf<GarpOrder>()
                val arr = obj.optJSONArray("orders")
                if (arr != null) {
                    created.addAll(parseOrders(arr, orders))
                } else {
                    val o = parseOrder(obj, orders[obj.optString("id")])
                    if (o.id.isNotEmpty()) created.add(o)
                }
                if (created.isNotEmpty()) {
                    var next = orders
                    for (o in created) next = next + (o.id to o)
                    orders = next
                    val first = created.first()
                    selectedId = first.id
                    addFeedback = if (created.size > 1) {
                        "${created.size} tiket berhasil ditambahkan."
                    } else {
                        "Tiket \"${first.merchant ?: first.id}\" mulai dipantau!"
                    }
                    addFeedbackError = false
                    page = GarpPage.MAP
                    showToast(if (fromShare) "Link Grab ditambahkan" else if (created.size > 1) "${created.size} pesanan ditambahkan" else "Pesanan ditambahkan")
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Gagal memproses link Grab."
                addFeedback = msg
                addFeedbackError = true
                showToast(msg, error = true)
            } finally {
                addBusy = false
            }
        }
    }

    fun refreshOrder(id: String) {
        val base = serverUrl
        if (base.isBlank()) return
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    httpSend("POST", "$base/api/orders/${Uri.encode(id)}/refresh")
                }
                val parsed = parseOrder(JSONObject(text), orders[id])
                if (parsed.id.isNotEmpty()) {
                    orders = orders + (parsed.id to parsed)
                    showToast("Data diperbarui")
                }
            } catch (e: Exception) {
                showToast(e.message ?: "Gagal memperbarui", error = true)
            }
        }
    }

    fun askDelete(order: GarpOrder) {
        val label = (order.merchant ?: "Pesanan") + (order.bookingCode?.let { " · $it" } ?: "")
        confirm = ConfirmRequest(
            orderId = order.id,
            title = "Hapus tiket ini?",
            body = "$label bakal hilang dari papan dan riwayat. Nggak bisa dibatalin.",
            okLabel = "Hapus tiket",
        )
    }

    fun dismissConfirm() {
        confirm = null
    }

    fun confirmDelete() {
        val req = confirm ?: return
        confirm = null
        val base = serverUrl
        if (base.isBlank()) return
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    httpSend("DELETE", "$base/api/orders/${Uri.encode(req.orderId)}")
                }
                orders = orders - req.orderId
                if (selectedId == req.orderId) selectedId = null
                if (drawerOrderId == req.orderId) drawerOrderId = null
                reconcileSelection()
                showToast("Tiket dihapus")
            } catch (e: Exception) {
                showToast(e.message ?: "Gagal menghapus pesanan", error = true)
            }
        }
    }

    fun reconcileSelection() {
        val actives = activeOrders
        if (actives.isEmpty()) {
            selectedId = null
            return
        }
        val current = selectedId?.let { orders[it] }
        if (current == null || !current.isActive) {
            selectedId = actives.first().id
        }
    }

    private fun startStream() {
        sseJob?.cancel()
        sseCall?.cancel()
        sseJob = scope.launch {
            var backoff = 1000L
            while (isActive) {
                val base = serverUrl
                if (base.isBlank()) {
                    delay(500)
                    continue
                }
                try {
                    connection = ConnState.CONNECTING
                    val req = Request.Builder()
                        .url("$base/api/stream")
                        .header("Accept", "text/event-stream")
                        .build()
                    val call = sseClient.newCall(req)
                    sseCall = call
                    val resp = withContext(Dispatchers.IO) { call.execute() }
                    if (!resp.isSuccessful) {
                        resp.close()
                        throw IOException("HTTP ${resp.code}")
                    }
                    connection = ConnState.CONNECTED
                    backoff = 1000L
                    withContext(Dispatchers.IO) {
                        val source = resp.body?.source() ?: throw IOException("empty body")
                        var eventName = ""
                        val data = StringBuilder()
                        while (isActive) {
                            val line = source.readUtf8Line() ?: break
                            when {
                                line.isEmpty() -> {
                                    if (data.isNotEmpty()) {
                                        val ev = eventName.ifEmpty { "message" }
                                        val payload = data.toString()
                                        eventName = ""
                                        data.setLength(0)
                                        withContext(Dispatchers.Main.immediate) { handleSseEvent(ev, payload) }
                                    }
                                }
                                line.startsWith("event:") -> eventName = line.removePrefix("event:").trim()
                                line.startsWith("data:") -> {
                                    if (data.isNotEmpty()) data.append('\n')
                                    data.append(line.removePrefix("data:").trim())
                                }
                            }
                        }
                    }
                    runCatching { resp.close() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    connection = ConnState.OFFLINE
                    runCatching { fetchSnapshot() }
                    if (isActive) {
                        delay(backoff)
                        backoff = (backoff * 2).coerceAtMost(15000L)
                    }
                }
            }
        }
    }

    private fun handleSseEvent(event: String, payload: String) {
        try {
            when (event) {
                "snapshot" -> {
                    val obj = JSONObject(payload)
                    val prev = orders
                    val next = LinkedHashMap<String, GarpOrder>()
                    obj.optJSONArray("orders")?.let { arr ->
                        for (o in parseOrders(arr, prev)) next[o.id] = o
                    }
                    orders = next
                    obj.optJSONObject("stats")?.let { stats = parseStats(it) }
                    reconcileSelection()
                }
                "order" -> {
                    val obj = JSONObject(payload)
                    val id = obj.optString("id")
                    if (id.isNotEmpty()) {
                        val prev = orders[id]
                        val parsed = parseOrder(obj, prev)
                        orders = orders + (id to parsed)
                        if (prev != null && prev.isActive && !parsed.isActive) {
                            showToast("${parsed.merchant ?: "Pesanan"}: ${statusLabel(parsed.status)}")
                        }
                        reconcileSelection()
                    }
                }
                "stats" -> {
                    stats = parseStats(JSONObject(payload))
                }
                "removed" -> {
                    val id = JSONObject(payload).optString("id")
                    if (id.isNotEmpty()) {
                        orders = orders - id
                        if (selectedId == id) selectedId = null
                        if (drawerOrderId == id) drawerOrderId = null
                        reconcileSelection()
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun fetchSnapshot() {
        val base = serverUrl
        if (base.isBlank()) return
        try {
            val ordersText = withContext(Dispatchers.IO) { httpGet("$base/api/orders") }
            val statsText = withContext(Dispatchers.IO) { httpGet("$base/api/stats") }
            val prev = orders
            val arr = JSONArray(ordersText)
            val next = LinkedHashMap<String, GarpOrder>()
            for (o in parseOrders(arr, prev)) next[o.id] = o
            orders = next
            stats = parseStats(JSONObject(statsText))
            reconcileSelection()
        } catch (_: Exception) {
        }
    }

    private fun httpGet(url: String): String {
        val req = Request.Builder().url(url).get().build()
        apiClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException(parseError(text, resp.code))
            return text
        }
    }

    private fun httpSend(method: String, url: String, json: JSONObject? = null): String {
        val media = "application/json; charset=utf-8".toMediaType()
        val builder = Request.Builder().url(url)
        when (method) {
            "POST" -> builder.post((json?.toString() ?: "{}").toRequestBody(media))
            "DELETE" -> builder.delete()
            else -> builder.get()
        }
        apiClient.newCall(builder.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException(parseError(text, resp.code))
            return text
        }
    }

    private fun parseError(text: String, code: Int): String {
        return try {
            JSONObject(text).optString("error").takeIf { it.isNotEmpty() } ?: "HTTP $code"
        } catch (_: Exception) {
            "HTTP $code"
        }
    }
}
