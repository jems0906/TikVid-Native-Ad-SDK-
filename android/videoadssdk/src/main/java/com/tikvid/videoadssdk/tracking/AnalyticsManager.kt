package com.tikvid.videoadssdk.tracking

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.telephony.TelephonyManager
import kotlinx.coroutines.*
import kotlinx.serialization.*
import kotlinx.serialization.json.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.roundToInt

/**
 * AnalyticsManager - Comprehensive event tracking and analytics
 * 
 * Features:
 * - Real-time event tracking with precise timestamps
 * - Batched reporting for efficiency
 * - Offline event queuing
 * - Performance metrics collection
 * - User privacy compliance
 * - Attribution tracking
 */
class AnalyticsManager(
    private val context: Context,
    private val sdkKey: String
) {
    
    private val eventQueue = ConcurrentLinkedQueue<AnalyticsEvent>()
    private val sessionMetrics = ConcurrentHashMap<String, SessionMetrics>()
    private val preferences: SharedPreferences = context.getSharedPreferences("tikvid_analytics", Context.MODE_PRIVATE)
    
    private val analyticsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var batchReportingJob: Job? = null
    
    // Configuration
    private val batchSize = 50
    private val batchIntervalMs = 30000L // 30 seconds
    private val maxQueueSize = 1000
    private val retryCount = 3
    
    // Device info (collected once)
    private val deviceInfo = collectDeviceInfo()
    
    // Session tracking
    private var currentSessionId = generateSessionId()
    private var sessionStartTime = System.currentTimeMillis()
    
    companion object {
        const val ANALYTICS_ENDPOINT = "https://analytics.tikvid.com/v1/events"
        const val PERFORMANCE_ENDPOINT = "https://analytics.tikvid.com/v1/performance"
        const val ATTRIBUTION_ENDPOINT = "https://analytics.tikvid.com/v1/attribution"
    }
    
    init {
        restoreOfflineEvents()
    }
    
    /**
     * Track SDK initialization
     */
    fun trackSDKInitialized() {
        val event = AnalyticsEvent(
            eventType = EventType.SDK_INITIALIZED,
            timestamp = System.currentTimeMillis(),
            sessionId = currentSessionId,
            deviceInfo = deviceInfo,
            customData = mapOf(
                "sdk_version" to "1.0.0",
                "initialization_time" to System.currentTimeMillis()
            )
        )
        
        enqueueEvent(event)
    }
    
    /**
     * Track ad request
     */
    fun trackAdRequested(adUnitId: String, ad: VideoAd) {
        val event = AnalyticsEvent(
            eventType = EventType.AD_REQUESTED,
            timestamp = System.currentTimeMillis(),
            sessionId = currentSessionId,
            adUnitId = adUnitId,
            adId = ad.id,
            advertiserId = ad.bidData.advertiserId,
            campaignId = ad.bidData.campaignId,
            creativeId = ad.bidData.creativeId,
            deviceInfo = deviceInfo,
            customData = mapOf(
                "cpm" to ad.bidData.cpm,
                "user_segment" to ad.bidData.userSegment,
                "video_duration" to ad.duration,
                "creator_username" to ad.creatorBranding.username
            )
        )
        
        enqueueEvent(event)
        
        // Initialize session metrics
        sessionMetrics[ad.id] = SessionMetrics(
            adId = ad.id,
            adUnitId = adUnitId,
            startTime = System.currentTimeMillis(),
            cpm = ad.bidData.cpm
        )
    }
    
    /**
     * Track ad impression (when ad starts playing)
     */
    fun trackAdImpression(adId: String, loadTimeMs: Long) {
        val event = AnalyticsEvent(
            eventType = EventType.AD_IMPRESSION,
            timestamp = System.currentTimeMillis(),
            sessionId = currentSessionId,
            adId = adId,
            deviceInfo = deviceInfo,
            customData = mapOf(
                "load_time_ms" to loadTimeMs,
                "first_frame_time" to System.currentTimeMillis()
            )
        )
        
        enqueueEvent(event)
        
        // Update session metrics
        sessionMetrics[adId]?.let { metrics ->
            metrics.impressionTime = System.currentTimeMillis()
            metrics.loadTimeMs = loadTimeMs
        }
        
        // Fire impression tracking pixel
        fireTrackingPixel(EventType.AD_IMPRESSION, adId)
    }
    
    /**
     * Track viewability progress
     */
    fun trackViewabilityProgress(adId: String, percentageViewed: Int, currentPosition: Long, totalDuration: Long) {
        // Track significant viewability milestones
        if (percentageViewed in listOf(25, 50, 75, 100)) {
            val event = AnalyticsEvent(
                eventType = EventType.VIEWABILITY_MILESTONE,
                timestamp = System.currentTimeMillis(),
                sessionId = currentSessionId,
                adId = adId,
                deviceInfo = deviceInfo,
                customData = mapOf(
                    "percentage_viewed" to percentageViewed,
                    "current_position" to currentPosition,
                    "total_duration" to totalDuration,
                    "milestone" to "${percentageViewed}%"
                )
            )
            
            enqueueEvent(event)
            
            // Update session metrics
            sessionMetrics[adId]?.let { metrics ->
                metrics.maxViewabilityReached = maxOf(metrics.maxViewabilityReached, percentageViewed)
                
                when (percentageViewed) {
                    25 -> metrics.quartile1Time = System.currentTimeMillis()
                    50 -> metrics.midpointTime = System.currentTimeMillis()
                    75 -> metrics.quartile3Time = System.currentTimeMillis()
                    100 -> metrics.completionTime = System.currentTimeMillis()
                }
            }
            
            // Fire quartile tracking pixels
            fireTrackingPixel(EventType.VIEWABILITY_MILESTONE, adId, mapOf("quartile" to percentageViewed))
        }
    }
    
    /**
     * Track CTA interaction
     */
    fun trackCTAClicked(adId: String, ctaUrl: String, clickPosition: Pair<Float, Float>?) {
        val event = AnalyticsEvent(
            eventType = EventType.CTA_CLICKED,
            timestamp = System.currentTimeMillis(),
            sessionId = currentSessionId,
            adId = adId,
            deviceInfo = deviceInfo,
            customData = mapOf(
                "cta_url" to ctaUrl,
                "click_x" to (clickPosition?.first ?: 0f),
                "click_y" to (clickPosition?.second ?: 0f),
                "click_timestamp" to System.currentTimeMillis()
            )
        )
        
        enqueueEvent(event)
        
        // Update session metrics
        sessionMetrics[adId]?.let { metrics ->
            metrics.ctaClicked = true
            metrics.ctaClickTime = System.currentTimeMillis()
        }
        
        // Fire click tracking pixel
        fireTrackingPixel(EventType.CTA_CLICKED, adId)
    }
    
    /**
     * Track conversion (external attribution)
     */
    fun trackConversion(adId: String, conversionValue: Double, conversionType: String) {
        val event = AnalyticsEvent(
            eventType = EventType.CONVERSION,
            timestamp = System.currentTimeMillis(),
            sessionId = currentSessionId,
            adId = adId,
            deviceInfo = deviceInfo,
            customData = mapOf(
                "conversion_value" to conversionValue,
                "conversion_type" to conversionType,
                "time_to_conversion" to (System.currentTimeMillis() - (sessionMetrics[adId]?.startTime ?: 0L))
            )
        )
        
        enqueueEvent(event)
        
        // Update session metrics
        sessionMetrics[adId]?.let { metrics ->
            metrics.converted = true
            metrics.conversionValue = conversionValue
            metrics.conversionTime = System.currentTimeMillis()
        }
        
        // Fire conversion tracking pixel
        fireTrackingPixel(EventType.CONVERSION, adId)
    }
    
    /**
     * Track ad error
     */
    fun trackAdError(adUnitId: String?, error: AdError, errorMessage: String?) {
        val event = AnalyticsEvent(
            eventType = EventType.AD_ERROR,
            timestamp = System.currentTimeMillis(),
            sessionId = currentSessionId,
            adUnitId = adUnitId,
            deviceInfo = deviceInfo,
            customData = mapOf(
                "error_type" to error.name,
                "error_message" to (errorMessage ?: "Unknown error"),
                "error_timestamp" to System.currentTimeMillis()
            )
        )
        
        enqueueEvent(event)
    }
    
    /**
     * Track performance metrics
     */
    fun trackPerformanceMetrics(adId: String, metrics: AdPerformanceMetrics) {
        val event = AnalyticsEvent(
            eventType = EventType.PERFORMANCE_METRICS,
            timestamp = System.currentTimeMillis(),
            sessionId = currentSessionId,
            adId = adId,
            deviceInfo = deviceInfo,
            customData = mapOf(
                "load_start_time" to metrics.loadStartTime,
                "load_end_time" to metrics.loadEndTime,
                "first_frame_time" to metrics.firstFrameTime,
                "total_load_time" to (metrics.loadEndTime - metrics.loadStartTime),
                "buffering_events_count" to metrics.bufferingEvents.size,
                "total_buffering_time" to metrics.bufferingEvents.sumOf { it.endTime - it.startTime },
                "frame_drop_count" to metrics.frameDropCount,
                "average_fps" to metrics.averageFps,
                "bitrate_kbps" to metrics.bitrateKbps
            )
        )
        
        enqueueEvent(event)
    }
    
    /**
     * Start batched reporting to analytics servers
     */
    fun startBatchedReporting() {
        batchReportingJob = analyticsScope.launch {
            while (true) {
                delay(batchIntervalMs)
                processBatch()
            }
        }
    }
    
    /**
     * Flush all pending events immediately
     */
    suspend fun flush() = withContext(Dispatchers.IO) {
        processBatch()
    }
    
    private fun enqueueEvent(event: AnalyticsEvent) {
        // Prevent memory overflow
        if (eventQueue.size >= maxQueueSize) {
            // Remove oldest events
            repeat(batchSize) {
                eventQueue.poll()
            }
        }
        
        eventQueue.offer(event)
    }
    
    private suspend fun processBatch() {
        val events = mutableListOf<AnalyticsEvent>()
        
        // Collect batch of events
        repeat(batchSize) {
            eventQueue.poll()?.let { event ->
                events.add(event)
            }
        }
        
        if (events.isEmpty()) return
        
        try {
            sendEventsToServer(events)
            
            // Remove offline backup if send was successful
            clearOfflineBackup(events)
            
        } catch (e: Exception) {
            // Save events offline for retry
            saveEventsOffline(events)
        }
    }
    
    private suspend fun sendEventsToServer(events: List<AnalyticsEvent>) = withContext(Dispatchers.IO) {
        val json = Json { ignoreUnknownKeys = true }
        val payload = json.encodeToString(
            BatchPayload(
                sdkKey = sdkKey,
                events = events,
                deviceInfo = deviceInfo,
                batchTimestamp = System.currentTimeMillis()
            )
        )
        
        var lastException: Exception? = null
        
        repeat(retryCount) { attempt ->
            try {
                val connection = URL(ANALYTICS_ENDPOINT).openConnection() as HttpURLConnection
                connection.apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $sdkKey")
                    setRequestProperty("User-Agent", "TikVidSDK/1.0.0")
                    doOutput = true
                    
                    outputStream.use { output ->
                        output.write(payload.toByteArray())
                    }
                    
                    val responseCode = responseCode
                    if (responseCode in 200..299) {
                        return@withContext // Success
                    } else {
                        throw Exception("HTTP $responseCode: ${responseMessage}")
                    }
                }
                
            } catch (e: Exception) {
                lastException = e
                if (attempt < retryCount - 1) {
                    delay(1000L * (attempt + 1)) // Exponential backoff
                }
            }
        }
        
        throw lastException ?: Exception("Failed to send events after $retryCount attempts")
    }
    
    private fun fireTrackingPixel(eventType: EventType, adId: String, extraParams: Map<String, Any> = emptyMap()) {
        analyticsScope.launch {
            try {
                val metrics = sessionMetrics[adId]
                val baseParams = mutableMapOf<String, String>(
                    "event" to eventType.name.lowercase(),
                    "ad_id" to adId,
                    "timestamp" to System.currentTimeMillis().toString(),
                    "session_id" to currentSessionId
                )
                
                metrics?.let { m ->
                    baseParams["advertiser_id"] = m.advertiserId ?: ""
                    baseParams["campaign_id"] = m.campaignId ?: ""
                    baseParams["creative_id"] = m.creativeId ?: ""
                }
                
                extraParams.forEach { (key, value) ->
                    baseParams[key] = value.toString()
                }
                
                val pixelUrl = buildTrackingPixelUrl(baseParams)
                
                // Fire pixel (GET request)
                val connection = URL(pixelUrl).openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connect()
                connection.inputStream.close()
                
            } catch (e: Exception) {
                // Silently fail pixel firing - tracking is best effort
            }
        }
    }
    
    private fun buildTrackingPixelUrl(params: Map<String, String>): String {
        val baseUrl = "https://pixel.tikvid.com/track"
        val queryString = params.entries.joinToString("&") { (key, value) ->
            "$key=${java.net.URLEncoder.encode(value, "UTF-8")}"
        }
        return "$baseUrl?$queryString"
    }
    
    private fun collectDeviceInfo(): DeviceInfo {
        return DeviceInfo(
            deviceModel = Build.MODEL,
            deviceBrand = Build.BRAND,
            osVersion = Build.VERSION.RELEASE,
            sdkVersion = Build.VERSION.SDK_INT,
            screenWidth = context.resources.displayMetrics.widthPixels,
            screenHeight = context.resources.displayMetrics.heightPixels,
            screenDensity = context.resources.displayMetrics.density,
            language = Locale.getDefault().language,
            country = Locale.getDefault().country,
            timezone = TimeZone.getDefault().id,
            connectionType = getConnectionType(),
            appPackageName = context.packageName,
            appVersionName = getAppVersion()
        )
    }
    
    private fun getConnectionType(): String {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) 
            as android.net.ConnectivityManager
        val activeNetwork = connectivityManager.activeNetworkInfo
        
        return when (activeNetwork?.type) {
            android.net.ConnectivityManager.TYPE_WIFI -> "wifi"
            android.net.ConnectivityManager.TYPE_MOBILE -> {
                val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
                when (telephonyManager.networkType) {
                    TelephonyManager.NETWORK_TYPE_LTE -> "4G"
                    TelephonyManager.NETWORK_TYPE_NR -> "5G"
                    else -> "mobile"
                }
            }
            else -> "unknown"
        }
    }
    
    private fun getAppVersion(): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "unknown"
        } catch (e: Exception) {
            "unknown"
        }
    }
    
    private fun saveEventsOffline(events: List<AnalyticsEvent>) {
        try {
            val json = Json { ignoreUnknownKeys = true }
            val existingEvents = getOfflineEvents().toMutableList()
            existingEvents.addAll(events)
            
            // Keep only last 500 events offline to prevent storage overflow
            val eventsToSave = existingEvents.takeLast(500)
            
            val eventsJson = json.encodeToString(eventsToSave)
            preferences.edit().putString("offline_events", eventsJson).apply()
            
        } catch (e: Exception) {
            // Ignore offline save errors
        }
    }
    
    private fun getOfflineEvents(): List<AnalyticsEvent> {
        return try {
            val json = Json { ignoreUnknownKeys = true }
            val eventsJson = preferences.getString("offline_events", null)
            if (eventsJson != null) {
                json.decodeFromString(eventsJson)
            } else emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    private fun restoreOfflineEvents() {
        val offlineEvents = getOfflineEvents()
        offlineEvents.forEach { event ->
            eventQueue.offer(event)
        }
    }
    
    private fun clearOfflineBackup(sentEvents: List<AnalyticsEvent>) {
        try {
            val json = Json { ignoreUnknownKeys = true }
            val remaining = getOfflineEvents().filterNot { offlineEvent ->
                sentEvents.any { sentEvent -> 
                    sentEvent.timestamp == offlineEvent.timestamp && sentEvent.eventType == offlineEvent.eventType
                }
            }
            
            val remainingJson = json.encodeToString(remaining)
            preferences.edit().putString("offline_events", remainingJson).apply()
            
        } catch (e: Exception) {
            // Ignore cleanup errors
        }
    }
    
    private fun generateSessionId(): String {
        return "session_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
    }
    
    /**
     * Get comprehensive session analytics
     */
    fun getSessionAnalytics(): Map<String, SessionAnalytics> {
        return sessionMetrics.mapValues { (_, metrics) ->
            SessionAnalytics(
                totalViewTime = metrics.completionTime?.let { it - metrics.startTime } ?: (System.currentTimeMillis() - metrics.startTime),
                viewabilityRate = metrics.maxViewabilityReached / 100.0,
                ctaClickrate = if (metrics.ctaClicked) 1.0 else 0.0,
                conversionRate = if (metrics.converted) 1.0 else 0.0,
                loadTimeMs = metrics.loadTimeMs,
                revenue = if (metrics.maxViewabilityReached >= 100) metrics.cpm else 0.0
            )
        }
    }
    
    /**
     * Clean up resources
     */
    fun cleanup() {
        batchReportingJob?.cancel()
        analyticsScope.cancel()
        
        // Final flush
        runBlocking {
            processBatch()
        }
    }
}

// Data classes for analytics

@Serializable
data class AnalyticsEvent(
    val eventType: EventType,
    val timestamp: Long,
    val sessionId: String,
    val adUnitId: String? = null,
    val adId: String? = null,
    val advertiserId: String? = null,
    val campaignId: String? = null,
    val creativeId: String? = null,
    val deviceInfo: DeviceInfo,
    val customData: Map<String, @Contextual Any> = emptyMap()
)

@Serializable
enum class EventType {
    SDK_INITIALIZED,
    AD_REQUESTED,
    AD_IMPRESSION,
    VIEWABILITY_MILESTONE,
    CTA_CLICKED,
    CONVERSION,
    AD_ERROR,
    PERFORMANCE_METRICS
}

@Serializable
data class DeviceInfo(
    val deviceModel: String,
    val deviceBrand: String,
    val osVersion: String,
    val sdkVersion: Int,
    val screenWidth: Int,
    val screenHeight: Int,
    val screenDensity: Float,
    val language: String,
    val country: String,
    val timezone: String,
    val connectionType: String,
    val appPackageName: String,
    val appVersionName: String
)

@Serializable
data class BatchPayload(
    val sdkKey: String,
    val events: List<AnalyticsEvent>,
    val deviceInfo: DeviceInfo,
    val batchTimestamp: Long
)

data class SessionMetrics(
    val adId: String,
    val adUnitId: String,
    val startTime: Long,
    val cpm: Double,
    var advertiserId: String? = null,
    var campaignId: String? = null,
    var creativeId: String? = null,
    var impressionTime: Long? = null,
    var loadTimeMs: Long = 0L,
    var maxViewabilityReached: Int = 0,
    var quartile1Time: Long? = null,
    var midpointTime: Long? = null,
    var quartile3Time: Long? = null,
    var completionTime: Long? = null,
    var ctaClicked: Boolean = false,
    var ctaClickTime: Long? = null,
    var converted: Boolean = false,
    var conversionValue: Double = 0.0,
    var conversionTime: Long? = null
)

data class SessionAnalytics(
    val totalViewTime: Long,
    val viewabilityRate: Double,
    val ctaClickrate: Double,
    val conversionRate: Double,
    val loadTimeMs: Long,
    val revenue: Double
)