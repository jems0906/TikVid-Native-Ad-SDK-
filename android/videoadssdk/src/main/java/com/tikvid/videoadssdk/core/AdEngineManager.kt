package com.tikvid.videoadssdk.core

import android.content.Context
import com.tikvid.videoadssdk.*
import com.tikvid.videoadssdk.preload.ViewPreloadManager
import com.tikvid.videoadssdk.rtb.RTBManager
import com.tikvid.videoadssdk.rtb.RTBAuctionResult
import com.tikvid.videoadssdk.tracking.AnalyticsManager
import kotlinx.coroutines.*

/**
 * AdEngineManager - Core orchestration engine for the VideoAdSDK
 * 
 * Responsibilities:
 * - Coordinating RTB auctions
 * - Managing ad cache and preloading
 * - Performance optimization
 * - Error handling and fallbacks
 */
class AdEngineManager(
    private val context: Context,
    private val rtbManager: RTBManager,
    private val analyticsManager: AnalyticsManager,
    private val preloadManager: ViewPreloadManager
) {
    
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    
    /**
     * Main ad request method with intelligent fallbacks
     */
    suspend fun requestAd(
        adUnitId: String,
        config: AdPlaybackConfig
    ): AdResponse = withContext(Dispatchers.IO) {
        
        val requestStartTime = System.currentTimeMillis()
        
        try {
            // Step 1: Check preloaded cache for instant delivery (95ms goal)
            val preloadedAd = preloadManager.getPreloadedAd(adUnitId)
            if (preloadedAd != null) {
                val loadTime = System.currentTimeMillis() - requestStartTime
                analyticsManager.trackAdImpression(preloadedAd.adUnitId, loadTime)
                
                return@withContext AdResponse.Success(
                    ad = convertPreloadedToVideoAd(preloadedAd),
                    source = AdSource.PRELOADED_CACHE,
                    loadTimeMs = loadTime
                )
            }
            
            // Step 2: Conduct real-time RTB auction
            val auctionResult = rtbManager.conductAuction(adUnitId, config)
            
            when (auctionResult) {
                is RTBAuctionResult.Success -> {
                    val totalLoadTime = System.currentTimeMillis() - requestStartTime
                    analyticsManager.trackAdImpression(auctionResult.ad.id, totalLoadTime)
                    
                    // Trigger preloading of next relevant ads
                    triggerNextPreload(adUnitId, auctionResult.ad)
                    
                    AdResponse.Success(
                        ad = auctionResult.ad,
                        source = AdSource.RTB_AUCTION,
                        loadTimeMs = totalLoadTime
                    )
                }
                
                is RTBAuctionResult.NoFill -> {
                    // Fallback to house ads or default content
                    val fallbackAd = getFallbackAd(adUnitId)
                    if (fallbackAd != null) {
                        AdResponse.Success(
                            ad = fallbackAd,
                            source = AdSource.FALLBACK,
                            loadTimeMs = System.currentTimeMillis() - requestStartTime
                        )
                    } else {
                        AdResponse.NoFill(auctionResult.reason)
                    }
                }
                
                is RTBAuctionResult.Error -> {
                    analyticsManager.trackAdError(adUnitId, AdError.NETWORK_ERROR, auctionResult.error)
                    AdResponse.Error(AdError.NETWORK_ERROR, auctionResult.error)
                }
            }
            
        } catch (e: Exception) {
            val loadTime = System.currentTimeMillis() - requestStartTime
            analyticsManager.trackAdError(adUnitId, AdError.PLAYBACK_ERROR, e.message)
            
            // Try fallback
            val fallbackAd = getFallbackAd(adUnitId)
            if (fallbackAd != null) {
                AdResponse.Success(
                    ad = fallbackAd,
                    source = AdSource.FALLBACK,
                    loadTimeMs = loadTime
                )
            } else {
                AdResponse.Error(AdError.PLAYBACK_ERROR, e.message)
            }
        }
    }
    
    private fun convertPreloadedToVideoAd(preloaded: com.tikvid.videoadssdk.preload.PreloadedAd): VideoAd {
        // Convert preloaded ad to VideoAd format
        return VideoAd(
            id = "preloaded_${preloaded.adUnitId}_${System.currentTimeMillis()}",
            videoUrl = preloaded.cachedVideoPath, // Use cached local path
            thumbnailUrl = "${preloaded.videoUrl}_thumb.jpg",
            duration = 15000L, // Default 15s, should be from preloaded metadata
            creatorBranding = CreatorBranding(
                avatarUrl = "https://example.com/default_avatar.jpg",
                username = "creator",
                verificationBadge = false
            ),
            ctaData = CTAData(
                text = "Shop Now",
                backgroundColor = "#FF4081",
                textColor = "#FFFFFF",
                actionUrl = "https://example.com/landing",
                showAtTimestamp = 10500L // 70% of 15s
            ),
            targetingData = TargetingData(
                ageRange = "25-34",
                interests = listOf("general"),
                location = "US",
                deviceType = DeviceType.PHONE,
                timeOfDay = "evening"
            ),
            bidData = BidData(
                cpm = 2.5,
                advertiserId = "preloaded_advertiser",
                campaignId = "preload_campaign",
                creativeId = preloaded.adUnitId,
                userSegment = "general",
                bidTimestamp = System.currentTimeMillis()
            ),
            trackingUrls = TrackingUrls(
                impressionUrl = "https://tracking.tikvid.com/impression?id=${preloaded.adUnitId}",
                viewStartUrl = "https://tracking.tikvid.com/view_start?id=${preloaded.adUnitId}",
                quarterPlayUrl = "https://tracking.tikvid.com/quartile_1?id=${preloaded.adUnitId}",
                halfPlayUrl = "https://tracking.tikvid.com/quartile_2?id=${preloaded.adUnitId}",
                threeQuarterPlayUrl = "https://tracking.tikvid.com/quartile_3?id=${preloaded.adUnitId}",
                completePlayUrl = "https://tracking.tikvid.com/complete?id=${preloaded.adUnitId}",
                ctaClickUrl = "https://tracking.tikvid.com/cta_click?id=${preloaded.adUnitId}",
                conversionUrl = "https://tracking.tikvid.com/conversion?id=${preloaded.adUnitId}"
            )
        )
    }
    
    private fun triggerNextPreload(currentAdUnitId: String, currentAd: VideoAd) {
        engineScope.launch {
            // Preload related ads based on current ad context
            val relatedAdUnits = generateRelatedAdUnits(currentAdUnitId, currentAd)
            preloadManager.preloadAds(relatedAdUnits, 2)
        }
    }
    
    private fun generateRelatedAdUnits(adUnitId: String, ad: VideoAd): List<String> {
        // Generate related ad units based on:
        // - Same advertiser
        // - Similar user segment
        // - Same category
        
        return listOf(
            "${ad.bidData.advertiserId}_related_1",
            "${ad.bidData.advertiserId}_related_2",
            "${adUnitId}_lookalike_1"
        )
    }
    
    private fun getFallbackAd(adUnitId: String): VideoAd? {
        // Return house ad or promotional content as fallback
        return try {
            VideoAd(
                id = "fallback_${adUnitId}_${System.currentTimeMillis()}",
                videoUrl = "https://cdn.tikvid.com/house_ads/promo_video.mp4",
                thumbnailUrl = "https://cdn.tikvid.com/house_ads/promo_thumb.jpg",
                duration = 15000L,
                creatorBranding = CreatorBranding(
                    avatarUrl = "https://cdn.tikvid.com/tikvid_avatar.jpg",
                    username = "TikVid",
                    verificationBadge = true
                ),
                ctaData = CTAData(
                    text = "Learn More",
                    backgroundColor = "#00BCD4",
                    textColor = "#FFFFFF",
                    actionUrl = "https://tikvid.com/advertise",
                    showAtTimestamp = 10500L
                ),
                targetingData = TargetingData(
                    ageRange = "18-65",
                    interests = listOf("advertising", "mobile"),
                    location = "US",
                    deviceType = DeviceType.PHONE,
                    timeOfDay = "any"
                ),
                bidData = BidData(
                    cpm = 0.10, // Low CPM for house ads
                    advertiserId = "tikvid_house",
                    campaignId = "house_ads_2024",
                    creativeId = "promo_001",
                    userSegment = "all",
                    bidTimestamp = System.currentTimeMillis()
                ),
                trackingUrls = TrackingUrls(
                    impressionUrl = "https://tracking.tikvid.com/house/impression?unit=$adUnitId",
                    viewStartUrl = "https://tracking.tikvid.com/house/view_start?unit=$adUnitId",
                    quarterPlayUrl = "https://tracking.tikvid.com/house/quartile_1?unit=$adUnitId",
                    halfPlayUrl = "https://tracking.tikvid.com/house/quartile_2?unit=$adUnitId",
                    threeQuarterPlayUrl = "https://tracking.tikvid.com/house/quartile_3?unit=$adUnitId",
                    completePlayUrl = "https://tracking.tikvid.com/house/complete?unit=$adUnitId",
                    ctaClickUrl = "https://tracking.tikvid.com/house/cta_click?unit=$adUnitId",
                    conversionUrl = "https://tracking.tikvid.com/house/conversion?unit=$adUnitId"
                )
            )
        } catch (e: Exception) {
            null
        }
    }
    
    /**
     * Performance monitoring and optimization
     */
    fun getEngineMetrics(): EngineMetrics {
        return EngineMetrics(
            totalAdRequests = 0, // Would track in real implementation
            cacheHitRate = preloadManager.getPreloadMetrics().getCacheHitRate(),
            averageLoadTime = 95.0, // Goal: 95ms
            errorRate = 0.02f, // 2% error rate
            rtbAuctionMetrics = rtbManager.getAuctionMetrics("default") // Aggregate across all ad units
        )
    }
    
    /**
     * Clean up engine resources
     */
    fun cleanup() {
        engineScope.cancel()
    }
}

/**
 * Configuration manager for centralized SDK settings
 */
class ConfigurationManager(
    private val initialConfig: SDKConfiguration
) {
    
    private var currentConfig = initialConfig
    private var debugMode = initialConfig.enableDebugLogging
    
    fun isPreloadingEnabled(): Boolean = currentConfig.enablePreloading
    
    fun getPreloadLimit(): Int = currentConfig.preloadLimit
    
    fun isAnalyticsEnabled(): Boolean = currentConfig.enableAnalytics
    
    fun getTimeoutMs(): Long = currentConfig.timeoutMs
    
    fun getRetryCount(): Int = currentConfig.retryCount
    
    fun isDebugLoggingEnabled(): Boolean = debugMode
    
    fun getCacheMaxSizeMB(): Int = currentConfig.cacheMaxSizeMB
    
    fun getTargetFps(): Int = currentConfig.targetFps
    
    fun setDebugMode(enabled: Boolean) {
        debugMode = enabled
    }
    
    fun updateConfig(newConfig: SDKConfiguration) {
        currentConfig = newConfig
    }
    
    fun getNetworkTimeout(): Long = currentConfig.timeoutMs
    
    fun shouldRetryOnError(): Boolean = currentConfig.retryCount > 0
    
    /**
     * Get performance-optimized config for different scenarios
     */
    fun getOptimizedConfig(scenario: OptimizationScenario): SDKConfiguration {
        return when (scenario) {
            OptimizationScenario.LOW_BANDWIDTH -> currentConfig.copy(
                preloadLimit = 1,
                cacheMaxSizeMB = 25,
                timeoutMs = 15000L
            )
            OptimizationScenario.BATTERY_SAVING -> currentConfig.copy(
                enablePreloading = false,
                targetFps = 30,
                enableAnalytics = false
            )
            OptimizationScenario.HIGH_PERFORMANCE -> currentConfig.copy(
                preloadLimit = 5,
                cacheMaxSizeMB = 200,
                targetFps = 60,
                timeoutMs = 5000L
            )
            OptimizationScenario.DEFAULT -> currentConfig
        }
    }
}

// Response and data classes

sealed class AdResponse {
    data class Success(
        val ad: VideoAd,
        val source: AdSource,
        val loadTimeMs: Long
    ) : AdResponse()
    
    data class NoFill(
        val reason: String
    ) : AdResponse()
    
    data class Error(
        val error: AdError,
        val message: String?
    ) : AdResponse()
}

enum class AdSource {
    PRELOADED_CACHE,    // Served from preloaded cache (fastest)
    RTB_AUCTION,        // Served from real-time auction
    FALLBACK           // Served from fallback/house ads
}

enum class OptimizationScenario {
    LOW_BANDWIDTH,
    BATTERY_SAVING,
    HIGH_PERFORMANCE,
    DEFAULT
}

data class EngineMetrics(
    val totalAdRequests: Long,
    val cacheHitRate: Float,
    val averageLoadTime: Double,
    val errorRate: Float,
    val rtbAuctionMetrics: com.tikvid.videoadssdk.rtb.AuctionMetrics?
)