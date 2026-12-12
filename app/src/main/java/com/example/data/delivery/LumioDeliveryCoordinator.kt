package com.example.data.delivery

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.service.notification.StatusBarNotification
import com.example.data.audio.LumioMediaCoordinator
import com.example.data.audio.LumioMediaNotificationService
import com.example.data.preferences.LumioWidgetStateStore
import com.example.model.DeliveryStage
import com.example.model.DeliverySyncState
import com.example.model.DeliveryTimelineEvent
import com.example.model.TrackedDelivery
import com.example.widget.LumioAppWidgetProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Unified on-device Delivery & Parcel coordinator.
 *
 * - Listens to live status notifications from ANY shopping, courier, or food-delivery app
 *   via Android Notification Access (strictly on-device, ignoring chat/social/system noise).
 * - Supports full manual add, edit, pin, stage advancement, and removal inside Lumio.
 * - Persists synchronously to LumioWidgetStateStore so in-app Compose UI and all Home Screen
 *   Track Hub & Delivery widgets (2x2, 4x2, 4x4) remain instantaneously synchronized.
 */
object LumioDeliveryCoordinator {

    private val lock = Any()
    private val _state = MutableStateFlow(DeliverySyncState())
    val state: StateFlow<DeliverySyncState> = _state.asStateFlow()

    @Volatile
    private var initialized = false

    @Volatile
    private var widgetSyncCallback: ((Context) -> Unit)? = null

    private val excludedPackageHints = listOf(
        "whatsapp", "telegram", "messenger", "orca", "instagram", "snapchat",
        "discord", "slack", "teams", "signal", "viber", "wechat", "tencent.mm",
        "jp.naver.line", "facebook.katana", "twitter", "x.android", "reddit",
        "messaging", "mms", "sms", "dialer", "telecom", "incallui", "contacts",
        "spotify", "youtube", "music", "podcast", "audible", "soundcloud",
        "chrome", "firefox", "brave", "opera", "webview",
        "calendar", "deskclock", "clock", "alarm", "calculator", "camera",
        "gallery", "photos", "settings", "systemui", "launcher", "vending",
        "gm", "gmail", "outlook", "yahoomail", "protonmail", "email",
    )

    private val knownDeliveryPackageHints = listOf(
        // Shopping & E-commerce
        "amazon", "flipkart", "myntra", "meesho", "ajio", "nykaa", "tatacliq",
        "snapdeal", "shopclues", "jiomart", "croma", "reliancedigital", "firstcry",
        "target", "walmart", "ebay", "aliexpress", "alibaba", "shein", "temu",
        "bestbuy", "shopify", "arrive", "shop.android", "etsy", "nike", "adidas",
        "zara", "hm.goe", "ikea", "costco", "wayfair", "chewy", "sephora",
        "mercadolibre", "shopee", "lazada", "tokopedia", "zalando", "asos", "noon",
        // Couriers & Parcel Trackers
        "dhl", "fedex", "ups", "usps", "bluedart", "delhivery", "dtdc", "ekart",
        "shadowfax", "shiprocket", "xpressbees", "ecomexpress", "indiapost",
        "royalmail", "dpd", "gls", "hermes", "evri", "postnl", "aramex",
        "purolator", "canadapost", "auspost", "aftership", "17track", "parcel",
        "trackchecker", "routepackage", "route", "ontrac", "lasership", "sfexpress",
        // Food & Quick Commerce
        "swiggy", "zomato", "blinkit", "grofers", "zepto", "bigbasket", "dunzo",
        "ubereats", "uber", "doordash", "grubhub", "deliveroo", "grab", "instacart",
        "gopuff", "wolt", "foodpanda", "glovo", "justeat", "postmates", "seamless",
        "rappi", "dominos", "pizzahut", "mcdonalds", "starbucks", "kfc", "subway",
        "eatclub", "eatsure", "licious", "milk", "countrydelight", "bbdaily",
    )

    private val strongDeliveryKeywords = listOf(
        "out for delivery", "arriving in", "arriving today", "arriving tomorrow",
        "arriving by", "arrives today", "arrives by", "arriving soon", "arriving now",
        "on the way", "on its way", "order delivered", "package delivered",
        "parcel delivered", "shipment delivered", "has been delivered", "was delivered",
        "delivered at", "delivered to", "left at door", "left at front",
        "order confirmed", "order placed", "order packed", "order shipped",
        "order dispatched", "has shipped", "item shipped", "shipment", "in transit",
        "picked up your order", "order picked up", "delivery partner",
        "delivery executive", "delivery agent", "rider is", "driver is",
        "valet is", "preparing your order", "being prepared", "kitchen is preparing",
        "handed to courier", "reached nearest hub", "courier hub", "tracking #",
        "tracking id", "tracking number", "awb", "mins away", "min away",
        "minutes away", "at your door", "at your doorstep", "reaching in",
        "dropping off", "drop-off", "parcel", "courier",
    )

    private val promoNoiseKeywords = listOf(
        "flat 50%", "flat 40%", "flat 30%", "flat 20%", "up to 50%", "up to 60%",
        "up to 70%", "up to 80%", "% off", "promo code", "use code", "coupon",
        "flash sale", "mega sale", "big billion", "deal of the day", "cart waiting",
        "items in your cart", "wishlist", "price dropped", "cashback", "win ₹",
        "win $", "freebie", "limited time offer", "shop now", "order now & save",
        "craving", "hungry?", "missed you", "rate your", "leave a review",
    )

    private val etaMinutesRegex = Regex(
        pattern = """(?:in\s+)?(\d{1,3})\s*(?:-\s*\d{1,3}\s*)?(?:mins?|minutes?)(?:\s+away)?""",
        option = RegexOption.IGNORE_CASE,
    )
    private val etaTimeWindowRegex = Regex(
        pattern = """\b(\d{1,2}(?::\d{2})?\s*(?:[-–]\s*\d{1,2}(?::\d{2})?)?\s*(?:AM|PM))\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val etaDateRegex = Regex(
        pattern = """\b((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+\d{1,2})\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val trackingCodeRegex = Regex(
        pattern = """(?:order\s*(?:id|no\.?|#)?|awb|tracking\s*(?:id|no\.?|#)?|#)\s*[:#-]?\s*([A-Z0-9-]{4,18})""",
        option = RegexOption.IGNORE_CASE,
    )

    fun init(context: Context, onWidgetSyncNeeded: ((Context) -> Unit)? = null) {
        val appCtx = context.applicationContext
        if (onWidgetSyncNeeded != null) {
            widgetSyncCallback = onWidgetSyncNeeded
        }
        synchronized(lock) {
            val saved = sortDeliveries(LumioWidgetStateStore.readDeliveries(appCtx))
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(appCtx)
            _state.value = DeliverySyncState(
                deliveries = saved,
                notificationAccessGranted = granted,
            )
            initialized = true
        }
        if (LumioMediaCoordinator.isNotificationAccessGranted(appCtx)) {
            LumioMediaNotificationService.scanActiveNotificationsNow()
        }
    }

    fun currentState(context: Context): DeliverySyncState {
        val appCtx = context.applicationContext
        if (!initialized) {
            init(appCtx)
        }
        val saved = sortDeliveries(LumioWidgetStateStore.readDeliveries(appCtx))
        val granted = LumioMediaCoordinator.isNotificationAccessGranted(appCtx)
        val snapshot = DeliverySyncState(
            deliveries = saved,
            notificationAccessGranted = granted,
        )
        _state.value = snapshot
        return snapshot
    }

    fun onNotificationListenerStateChanged(context: Context, connected: Boolean) {
        val appCtx = context.applicationContext
        if (!initialized) init(appCtx)
        val granted = connected || LumioMediaCoordinator.isNotificationAccessGranted(appCtx)
        val saved = sortDeliveries(LumioWidgetStateStore.readDeliveries(appCtx))
        _state.value = DeliverySyncState(deliveries = saved, notificationAccessGranted = granted)
        if (granted) {
            LumioMediaNotificationService.scanActiveNotificationsNow()
        }
        notifyWidgets(appCtx)
    }

    fun refreshPermissionAndRescan(context: Context, notifyWidgets: Boolean = true): Int {
        val appCtx = context.applicationContext
        if (!initialized) init(appCtx)
        val granted = LumioMediaCoordinator.isNotificationAccessGranted(appCtx)
        val scannedCount = if (granted) {
            LumioMediaNotificationService.scanActiveNotificationsNow()
        } else {
            0
        }
        val saved = sortDeliveries(LumioWidgetStateStore.readDeliveries(appCtx))
        _state.value = DeliverySyncState(
            deliveries = saved,
            notificationAccessGranted = granted,
        )
        if (notifyWidgets) {
            notifyWidgets(appCtx)
        }
        return scannedCount
    }

    fun processActiveNotifications(context: Context, notifications: Array<StatusBarNotification>): Int {
        val appCtx = context.applicationContext
        if (!initialized) init(appCtx)
        var detected = 0
        notifications.forEach { sbn ->
            if (processNotification(appCtx, sbn, notifyWidgets = false)) {
                detected++
            }
        }
        if (detected > 0) {
            notifyWidgets(appCtx)
        }
        return detected
    }

    fun processNotification(
        context: Context,
        sbn: StatusBarNotification?,
        notifyWidgets: Boolean = true,
    ): Boolean {
        if (sbn == null) return false
        val appCtx = context.applicationContext
        val pkg = sbn.packageName.orEmpty()
        if (pkg.isBlank() || pkg == appCtx.packageName) return false

        val pkgLower = pkg.lowercase(Locale.US)
        if (excludedPackageHints.any { pkgLower.contains(it) }) return false

        val notification = sbn.notification ?: return false
        val extras = notification.extras ?: return false

        // Ignore media-style or group-summary notifications
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return false
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return false

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val combinedBody = listOf(bigText, text, subText)
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
        val fullText = listOf(title, bigText, text, subText)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        if (fullText.length < 4) return false

        val lower = fullText.lowercase(Locale.US)
        val isKnownDeliveryApp = knownDeliveryPackageHints.any { pkgLower.contains(it) }
        val hasStrongSignal = strongDeliveryKeywords.any { lower.contains(it) }
        val isPromoSpam = promoNoiseKeywords.any { lower.contains(it) }

        // Require delivery status signal (prevents marketing spam even from shopping/food apps)
        if (!hasStrongSignal) return false
        if (isPromoSpam && !hasLiveLogisticsOverride(lower)) return false

        // For completely unknown packages, require a high-confidence tracking/logistics status phrase
        if (!isKnownDeliveryApp && !hasHighConfidenceGenericDeliveryPhrase(lower)) return false

        val appLabel = resolveAppLabel(appCtx, pkg)
        val stage = inferStage(lower)
        val trackingCode = extractTrackingCode(fullText)
        val etaLabel = extractEtaLabel(fullText, stage)
        val progressPercent = extractProgressPercent(extras, stage)
        val itemTitle = extractItemTitle(title, combinedBody, appLabel)
        val statusDetail = extractStatusDetail(combinedBody, title, stage)
        val timeLabel = formatShortTime(sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis())

        val stableId = if (trackingCode.isNotBlank()) {
            "auto:${pkgLower}:${trackingCode.lowercase(Locale.US)}"
        } else {
            val notifStable = sbn.tag?.takeIf { it.isNotBlank() } ?: sbn.id.toString()
            "auto:${pkgLower}:$notifStable"
        }

        synchronized(lock) {
            val current = LumioWidgetStateStore.readDeliveries(appCtx).toMutableList()
            val existingIdx = current.indexOfFirst {
                it.id == stableId ||
                    (it.isAutoDetected && it.sourcePackage == pkg &&
                        trackingCode.isNotBlank() && it.trackingCode.equals(trackingCode, ignoreCase = true)) ||
                    (it.isAutoDetected && it.sourcePackage == pkg &&
                        it.stage != DeliveryStage.DELIVERED &&
                        it.itemTitle.equals(itemTitle, ignoreCase = true))
            }

            val updatedItem = if (existingIdx >= 0) {
                val prev = current[existingIdx]
                val newEvent = DeliveryTimelineEvent(
                    label = statusDetail.ifBlank { stage.displayLabel },
                    timeLabel = timeLabel,
                )
                val mergedEvents = if (prev.events.lastOrNull()?.label.equals(newEvent.label, ignoreCase = true)) {
                    prev.events.dropLast(1) + newEvent
                } else {
                    (prev.events + newEvent).takeLast(5)
                }
                prev.copy(
                    itemTitle = if (itemTitle.isNotBlank() && !itemTitle.endsWith("Order")) itemTitle else prev.itemTitle,
                    carrierOrApp = appLabel,
                    stage = stage,
                    progressPercent = progressPercent,
                    etaLabel = etaLabel,
                    statusDetail = statusDetail,
                    trackingCode = trackingCode.ifBlank { prev.trackingCode },
                    updatedAtMillis = System.currentTimeMillis(),
                    events = mergedEvents,
                )
            } else {
                TrackedDelivery(
                    id = stableId,
                    itemTitle = itemTitle,
                    carrierOrApp = appLabel,
                    sourcePackage = pkg,
                    stage = stage,
                    progressPercent = progressPercent,
                    etaLabel = etaLabel,
                    statusDetail = statusDetail,
                    trackingCode = trackingCode,
                    isAutoDetected = true,
                    isPinned = false,
                    updatedAtMillis = System.currentTimeMillis(),
                    events = listOf(
                        DeliveryTimelineEvent(
                            label = statusDetail.ifBlank { stage.displayLabel },
                            timeLabel = timeLabel,
                        )
                    ),
                )
            }

            if (existingIdx >= 0) {
                current[existingIdx] = updatedItem
            } else {
                current.add(0, updatedItem)
            }

            val sorted = sortDeliveries(current).take(20)
            persistAndEmitLocked(appCtx, sorted)
        }

        if (notifyWidgets) {
            notifyWidgets(appCtx)
        }
        return true
    }

    fun addOrUpdateManualDelivery(
        context: Context,
        existingId: String? = null,
        itemTitle: String,
        carrierOrApp: String,
        stage: DeliveryStage,
        etaLabel: String,
        statusDetail: String = "",
        trackingCode: String = "",
        pinAsPrimary: Boolean = false,
    ): TrackedDelivery {
        val appCtx = context.applicationContext
        val cleanTitle = itemTitle.trim().ifBlank { "Package" }
        val cleanCarrier = carrierOrApp.trim().ifBlank { "Courier" }
        val cleanEta = etaLabel.trim().ifBlank {
            if (stage == DeliveryStage.DELIVERED) "Delivered" else "Today"
        }
        val cleanDetail = statusDetail.trim().ifBlank { stage.displayLabel }
        val cleanCode = trackingCode.trim()
        val nowTime = formatShortTime(System.currentTimeMillis())

        val result: TrackedDelivery
        synchronized(lock) {
            val current = LumioWidgetStateStore.readDeliveries(appCtx).toMutableList()
            val idx = if (existingId != null) current.indexOfFirst { it.id == existingId } else -1

            if (pinAsPrimary) {
                for (i in current.indices) {
                    if (current[i].isPinned && current[i].id != existingId) {
                        current[i] = current[i].copy(isPinned = false)
                    }
                }
            }

            result = if (idx >= 0) {
                val prev = current[idx]
                val stageChanged = prev.stage != stage || prev.statusDetail != cleanDetail
                val nextEvents = if (stageChanged) {
                    (prev.events + DeliveryTimelineEvent(cleanDetail, nowTime)).takeLast(5)
                } else {
                    prev.events.ifEmpty { listOf(DeliveryTimelineEvent(cleanDetail, nowTime)) }
                }
                prev.copy(
                    itemTitle = cleanTitle,
                    carrierOrApp = cleanCarrier,
                    stage = stage,
                    progressPercent = stage.defaultProgress,
                    etaLabel = cleanEta,
                    statusDetail = cleanDetail,
                    trackingCode = cleanCode,
                    isPinned = if (pinAsPrimary) true else prev.isPinned,
                    updatedAtMillis = System.currentTimeMillis(),
                    events = nextEvents,
                ).also { current[idx] = it }
            } else {
                TrackedDelivery(
                    id = "manual:${UUID.randomUUID()}",
                    itemTitle = cleanTitle,
                    carrierOrApp = cleanCarrier,
                    sourcePackage = "",
                    stage = stage,
                    progressPercent = stage.defaultProgress,
                    etaLabel = cleanEta,
                    statusDetail = cleanDetail,
                    trackingCode = cleanCode,
                    isAutoDetected = false,
                    isPinned = pinAsPrimary || current.isEmpty(),
                    updatedAtMillis = System.currentTimeMillis(),
                    events = listOf(DeliveryTimelineEvent(cleanDetail, nowTime)),
                ).also { current.add(0, it) }
            }

            persistAndEmitLocked(appCtx, sortDeliveries(current))
        }
        notifyWidgets(appCtx)
        return result
    }

    fun togglePinDelivery(context: Context, deliveryId: String) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            val current = LumioWidgetStateStore.readDeliveries(appCtx)
            val targetWasPinned = current.firstOrNull { it.id == deliveryId }?.isPinned == true
            val updated = current.map { item ->
                when {
                    item.id == deliveryId -> item.copy(isPinned = !targetWasPinned)
                    !targetWasPinned && item.isPinned -> item.copy(isPinned = false)
                    else -> item
                }
            }
            persistAndEmitLocked(appCtx, sortDeliveries(updated))
        }
        notifyWidgets(appCtx)
    }

    fun advanceDeliveryStage(context: Context, deliveryId: String) {
        val appCtx = context.applicationContext
        val nowTime = formatShortTime(System.currentTimeMillis())
        synchronized(lock) {
            val current = LumioWidgetStateStore.readDeliveries(appCtx)
            val updated = current.map { item ->
                if (item.id == deliveryId) {
                    val next = item.stage.nextStage()
                    val nextDetail = next.displayLabel
                    val nextEta = if (next == DeliveryStage.DELIVERED) "Delivered" else item.etaLabel
                    item.copy(
                        stage = next,
                        progressPercent = next.defaultProgress,
                        etaLabel = nextEta,
                        statusDetail = nextDetail,
                        updatedAtMillis = System.currentTimeMillis(),
                        events = (item.events + DeliveryTimelineEvent(nextDetail, nowTime)).takeLast(5),
                    )
                } else {
                    item
                }
            }
            persistAndEmitLocked(appCtx, sortDeliveries(updated))
        }
        notifyWidgets(appCtx)
    }

    fun deleteDelivery(context: Context, deliveryId: String) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            val updated = LumioWidgetStateStore.readDeliveries(appCtx).filterNot { it.id == deliveryId }
            persistAndEmitLocked(appCtx, sortDeliveries(updated))
        }
        notifyWidgets(appCtx)
    }

    fun clearDelivered(context: Context) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            val updated = LumioWidgetStateStore.readDeliveries(appCtx)
                .filter { it.stage != DeliveryStage.DELIVERED }
            persistAndEmitLocked(appCtx, sortDeliveries(updated))
        }
        notifyWidgets(appCtx)
    }

    private fun persistAndEmitLocked(context: Context, sorted: List<TrackedDelivery>) {
        LumioWidgetStateStore.writeDeliveries(context, sorted, synchronous = true)
        val granted = LumioMediaCoordinator.isNotificationAccessGranted(context)
        _state.value = DeliverySyncState(
            deliveries = sorted,
            notificationAccessGranted = granted,
        )
    }

    private fun notifyWidgets(context: Context) {
        runCatching {
            context.sendBroadcast(
                Intent(LumioAppWidgetProvider.ACTION_SHARED_STATE_CHANGED)
                    .setPackage(context.packageName)
            )
        }
        widgetSyncCallback?.invoke(context)
            ?: LumioAppWidgetProvider.syncAllWidgetsAsync(context, fetchWeather = false)
    }

    private fun sortDeliveries(items: List<TrackedDelivery>): List<TrackedDelivery> =
        items.sortedWith(
            compareByDescending<TrackedDelivery> { it.isPinned }
                .thenBy { it.stage.urgencyRank }
                .thenByDescending { it.updatedAtMillis }
        )

    private fun hasLiveLogisticsOverride(lower: String): Boolean =
        listOf(
            "out for delivery", "order delivered", "package delivered", "parcel delivered",
            "arriving in", "mins away", "min away", "rider is", "driver is",
            "delivery partner", "has shipped", "order shipped", "order dispatched",
            "picked up your order", "in transit",
        ).any { lower.contains(it) }

    private fun hasHighConfidenceGenericDeliveryPhrase(lower: String): Boolean =
        listOf(
            "out for delivery", "order delivered", "package delivered", "parcel delivered",
            "has been delivered", "was delivered", "order shipped", "has shipped",
            "order dispatched", "in transit", "arriving in", "mins away", "minutes away",
            "delivery partner", "picked up your order", "preparing your order",
            "tracking #", "tracking id", "awb", "arriving today", "arriving tomorrow",
        ).any { lower.contains(it) }

    private fun inferStage(lower: String): DeliveryStage = when {
        listOf(
            "delivered", "dropped off", "left at door", "left at front",
            "handed to", "order completed", "completed delivery",
        ).any { lower.contains(it) } -> DeliveryStage.DELIVERED

        listOf(
            "out for delivery", "arriving in", "mins away", "min away", "minutes away",
            "on the way", "on its way", "rider is", "driver is", "delivery partner",
            "delivery executive", "delivery agent", "valet is", "picked up your order",
            "order picked up", "reaching in", "at your door", "doorstep",
            "arriving soon", "arriving now", "dropping off",
        ).any { lower.contains(it) } -> DeliveryStage.OUT_FOR_DELIVERY

        listOf(
            "in transit", "arrived at", "departed", "sorting", "facility",
            "customs", "hub", "en route", "on route", "arriving today", "arriving tomorrow",
        ).any { lower.contains(it) } -> DeliveryStage.IN_TRANSIT

        listOf(
            "shipped", "dispatched", "courier", "label created", "packed",
            "preparing your order", "being prepared", "kitchen is preparing",
            "ready for pickup",
        ).any { lower.contains(it) } -> DeliveryStage.SHIPPED

        else -> DeliveryStage.ORDERED
    }

    private fun extractProgressPercent(extras: android.os.Bundle, stage: DeliveryStage): Int {
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        if (max > 0 && !indeterminate && progress in 1..max) {
            return ((progress * 100f) / max).toInt().coerceIn(5, 100)
        }
        return stage.defaultProgress
    }

    private fun extractEtaLabel(text: String, stage: DeliveryStage): String {
        if (stage == DeliveryStage.DELIVERED) return "Delivered"
        etaMinutesRegex.find(text)?.let { match ->
            val mins = match.groupValues.getOrNull(1)?.toIntOrNull()
            if (mins != null && mins in 1..240) {
                return if (mins == 1) "1 min" else "$mins mins"
            }
        }
        etaTimeWindowRegex.find(text)?.let { match ->
            val win = match.groupValues.getOrNull(1)?.trim()
            if (!win.isNullOrBlank()) return win
        }
        val lower = text.lowercase(Locale.US)
        if (lower.contains("today") || lower.contains("tonight")) return "Today"
        if (lower.contains("tomorrow")) return "Tomorrow"
        etaDateRegex.find(text)?.let { match ->
            val d = match.groupValues.getOrNull(1)?.trim()
            if (!d.isNullOrBlank()) return d
        }
        return when (stage) {
            DeliveryStage.OUT_FOR_DELIVERY -> "Today"
            DeliveryStage.IN_TRANSIT -> "In transit"
            DeliveryStage.SHIPPED -> "Shipped"
            DeliveryStage.ORDERED -> "Confirmed"
            DeliveryStage.DELIVERED -> "Delivered"
        }
    }

    private fun extractTrackingCode(text: String): String {
        val match = trackingCodeRegex.find(text) ?: return ""
        val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
        return if (candidate.any { it.isDigit() }) candidate else ""
    }

    private fun extractItemTitle(title: String, body: String, appLabel: String): String {
        val candidate = title.ifBlank { body }
            .replace(Regex("""^(?:out for delivery|delivered|shipped|dispatched|order update|delivery update)\s*[:\-–·]\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^$appLabel\s*[:\-–·]\s*""", RegexOption.IGNORE_CASE), "")
            .trim()
        val cleaned = candidate.lineSequence().firstOrNull()?.trim().orEmpty()
        return when {
            cleaned.length in 3..46 -> cleaned
            cleaned.length > 46 -> cleaned.take(43).trimEnd() + "…"
            else -> "$appLabel Order"
        }
    }

    private fun extractStatusDetail(body: String, title: String, stage: DeliveryStage): String {
        val raw = body.ifBlank { title }.lineSequence().firstOrNull()?.trim().orEmpty()
        return when {
            raw.isBlank() -> stage.displayLabel
            raw.length <= 54 -> raw
            else -> raw.take(51).trimEnd() + "…"
        }
    }

    private fun resolveAppLabel(context: Context, packageName: String): String {
        val label = runCatching {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString().trim()
        }.getOrNull()
        if (!label.isNullOrBlank()) return label

        val lower = packageName.lowercase(Locale.US)
        val knownNames = listOf(
            "amazon" to "Amazon",
            "flipkart" to "Flipkart",
            "myntra" to "Myntra",
            "meesho" to "Meesho",
            "ajio" to "AJIO",
            "nykaa" to "Nykaa",
            "swiggy" to "Swiggy",
            "zomato" to "Zomato",
            "blinkit" to "Blinkit",
            "zepto" to "Zepto",
            "bigbasket" to "BigBasket",
            "ubereats" to "Uber Eats",
            "doordash" to "DoorDash",
            "instacart" to "Instacart",
            "deliveroo" to "Deliveroo",
            "grubhub" to "Grubhub",
            "dhl" to "DHL",
            "fedex" to "FedEx",
            "usps" to "USPS",
            "ups" to "UPS",
            "bluedart" to "BlueDart",
            "delhivery" to "Delhivery",
            "dtdc" to "DTDC",
            "walmart" to "Walmart",
            "target" to "Target",
            "ebay" to "eBay",
            "shopify" to "Shop",
            "temu" to "Temu",
            "shein" to "SHEIN",
            "aliexpress" to "AliExpress",
        )
        knownNames.firstOrNull { lower.contains(it.first) }?.let { return it.second }

        val segment = packageName.split('.').lastOrNull { it.length > 2 && it != "android" && it != "app" }
            ?: packageName.substringAfterLast('.')
        return segment.replaceFirstChar { it.uppercaseChar() }.ifBlank { "Delivery App" }
    }

    private fun formatShortTime(millis: Long): String =
        runCatching {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
        }.getOrDefault("Now")
}
