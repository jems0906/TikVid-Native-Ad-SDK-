/**
 * TikVid Native Video Ad SDK - Shared Data Models
 * 
 * Cross-platform compatible data structures for Android and iOS implementations.
 * These models define the core interfaces for video ads, targeting, RTB, and analytics.
 * 
 * @version 1.0.0
 * @since March 2026
 */
package com.tikvid.videoadssdk.models

/**
 * Video ad creative data structure
 */
data class VideoAd(
    val id: String,
    val videoUrl: String,
    val thumbnailUrl: String,
    val duration: Long, // milliseconds
    val creatorBranding: CreatorBranding,
    val ctaData: CTAData,
    val targetingData: TargetingData,
    val bidData: BidData,
    val trackingUrls: TrackingUrls
)

/**
 * Creator branding overlay configuration
 */
data class CreatorBranding(
    val avatarUrl: String,
    val username: String,
    val verificationBadge: Boolean,
    val overlayPosition: OverlayPosition = OverlayPosition.TOP_RIGHT
)

/**
 * Call-to-action configuration
 */
data class CTAData(
    val text: String,
    val backgroundColor: String,
    val textColor: String,
    val actionUrl: String,
    val showAtTimestamp: Long, // milliseconds - when to show CTA
    val animationType: CTAAnimation = CTAAnimation.SLIDE_UP,
    val displayDuration: Long = 5000L // how long to show CTA
)

/**
 * RTB bid information
 */
data class BidData(
    val cpm: Double,
    val advertiserId: String,
    val campaignId: String,
    val creativeId: String,
    val userSegment: String,
    val bidTimestamp: Long
)

/**
 * Targeting parameters for user segmentation
 */
data class TargetingData(
    val ageRange: String,
    val interests: List<String>,
    val location: String,
    val deviceType: DeviceType,
    val timeOfDay: String
)

/**
 * Event tracking URLs for analytics
 */
data class TrackingUrls(
    val impressionUrl: String,
    val viewStartUrl: String,
    val quarterPlayUrl: String,
    val halfPlayUrl: String,
    val threeQuarterPlayUrl: String,
    val completePlayUrl: String,
    val ctaClickUrl: String,
    val conversionUrl: String
)

/**
 * Ad playback configuration
 */
data class AdPlaybackConfig(
    val adUnitId: String,
    val autoPlay: Boolean = true,
    val muteInitially: Boolean = true,
    val preloadNext: Int = 3,
    val maxRetries: Int = 3,
    val timeoutMs: Long = 10000L,
    val enableGestures: Boolean = true
)

/**
 * Event callback configuration
 */
data class AdEvents(
    val onAdLoaded: (() -> Unit)? = null,
    val onAdStarted: (() -> Unit)? = null,
    val onAdPaused: (() -> Unit)? = null,
    val onAdResumed: (() -> Unit)? = null,
    val onAdCompleted: (() -> Unit)? = null,
    val onAdError: ((error: AdError) -> Unit)? = null,
    val onViewabilityChanged: ((percentage: Int) -> Unit)? = null,
    val onCTAClicked: ((ctaUrl: String) -> Unit)? = null,
    val onQuartileReached: ((quartile: Quartile) -> Unit)? = null
)

// Enums

enum class OverlayPosition {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CENTER
}

enum class CTAAnimation {
    SLIDE_UP, SLIDE_DOWN, FADE_IN, SCALE_IN, BOUNCE_IN
}

enum class DeviceType {
    PHONE, TABLET, TV, UNKNOWN
}

enum class AdError {
    NETWORK_ERROR,
    PARSING_ERROR,
    PLAYBACK_ERROR,
    TIMEOUT_ERROR,
    NO_INVENTORY,
    INVALID_AD_UNIT
}

enum class Quartile {
    FIRST_QUARTILE, // 25%
    MIDPOINT,       // 50%
    THIRD_QUARTILE, // 75%
    COMPLETE        // 100%
}

/**
 * Performance metrics for monitoring
 */
data class AdPerformanceMetrics(
    val loadStartTime: Long,
    val loadEndTime: Long,
    val firstFrameTime: Long,
    val bufferingEvents: List<BufferingEvent>,
    val frameDropCount: Int,
    val averageFps: Double,
    val bitrateKbps: Int
)

data class BufferingEvent(
    val startTime: Long,
    val endTime: Long,
    val reason: String
)