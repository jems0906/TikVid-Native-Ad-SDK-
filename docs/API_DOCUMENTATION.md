# TikVid VideoAdSDK API Documentation

## Table of Contents

1. [Getting Started](#getting-started)
2. [Android API Reference](#android-api-reference)
3. [iOS API Reference](#ios-api-reference)
4. [Data Models](#data-models)
5. [Event System](#event-system)
6. [Performance Monitoring](#performance-monitoring)
7. [Error Handling](#error-handling)
8. [Best Practices](#best-practices)

---

## Getting Started

### Minimum Requirements

**Android**
- API Level 21+ (Android 5.0)
- Kotlin 1.8.0+
- Jetpack Compose 1.5.0+
- ExoPlayer 2.19.1+

**iOS**
- iOS 14.0+
- Swift 5.7+
- SwiftUI support
- Xcode 14.0+

### SDK Initialization

Both platforms require initialization before use:

```kotlin
// Android
VideoAdSDK.initialize(
    context = applicationContext,
    sdkKey = "your_sdk_key",
    config = SDKConfiguration()
)
```

```swift  
// iOS
VideoAdSDK.shared.initialize(
    sdkKey: "your_sdk_key",
    configuration: SDKConfiguration()
)
```

---

## Android API Reference

### VideoAdSDK (Object)

Main SDK entry point providing static methods for ad operations.

#### Methods

##### `initialize(context: Context, sdkKey: String, config: SDKConfiguration)`

Initializes the SDK with required parameters.

**Parameters:**
- `context: Context` - Application context
- `sdkKey: String` - Your SDK authentication key
- `config: SDKConfiguration` - SDK configuration options

**Usage:**
```kotlin
VideoAdSDK.initialize(
    context = this,
    sdkKey = "sdk_key_12345",
    config = SDKConfiguration(
        enablePreloading = true,
        preloadLimit = 3
    )
)
```

##### `playAd(adUnitId: String, container: ViewGroup, events: AdEvents, config: AdPlaybackConfig): AdResult`

Plays a video ad in the specified container.

**Parameters:**
- `adUnitId: String` - Unique identifier for the ad placement
- `container: ViewGroup` - Android ViewGroup to render the ad
- `events: AdEvents` - Event callbacks (optional)
- `config: AdPlaybackConfig` - Playback configuration (optional)

**Returns:** `AdResult` - Success or error result

**Usage:**
```kotlin
val result = VideoAdSDK.playAd(
    adUnitId = "native_feed_1",
    container = videoContainer,
    events = AdEvents(
        onAdStarted = { println("Ad started") },
        onViewabilityChanged = { percentage ->
            println("Viewability: $percentage%")
        },
        onCTAClicked = { url ->
            println("CTA clicked: $url")
        }
    )
)
```

##### `preloadAds(adUnitIds: List<String>, count: Int)`

Preloads ads for faster delivery.

**Parameters:**
- `adUnitIds: List<String>` - List of ad unit IDs to preload
- `count: Int` - Number of ads to preload per unit

**Usage:**
```kotlin
VideoAdSDK.preloadAds(
    adUnitIds = listOf("feed_1", "feed_2", "feed_3"),
    count = 2
)
```

##### `updateUserProfile(targetingData: TargetingData)`

Updates user targeting information for better ad selection.

**Parameters:**
- `targetingData: TargetingData` - User demographic and interest data

**Usage:**
```kotlin
VideoAdSDK.updateUserProfile(
    TargetingData(
        ageRange = "25-34",
        interests = listOf("gaming", "tech", "shopping"),
        location = "US",
        deviceType = DeviceType.PHONE
    )
)
```

##### `getAdMetrics(sessionId: String): AdPerformanceMetrics?`

Retrieves performance metrics for a specific ad session.

**Parameters:**
- `sessionId: String` - Ad session identifier

**Returns:** `AdPerformanceMetrics?` - Performance data or null

**Usage:**
```kotlin
val metrics = VideoAdSDK.getAdMetrics(sessionId)
metrics?.let { 
    println("Load time: ${it.loadEndTime - it.loadStartTime}ms")
    println("Average FPS: ${it.averageFps}")
}
```

##### `pauseAllAds()`, `resumeAllAds()`, `cleanup()`

Lifecycle management methods.

**Usage:**
```kotlin
// In Activity/Fragment lifecycle
override fun onPause() {
    super.onPause()
    VideoAdSDK.pauseAllAds()
}

override fun onResume() {
    super.onResume()
    VideoAdSDK.resumeAllAds()
}

override fun onDestroy() {
    super.onDestroy()
    VideoAdSDK.cleanup()
}
```

---

## iOS API Reference 

### VideoAdSDK (Class)

Main SDK class accessed via shared singleton.

#### Properties

##### `shared: VideoAdSDK`

Singleton instance of the SDK.

##### `sdkState: SDKState` 

Published property indicating current SDK state.

#### Methods

##### `initialize(sdkKey: String, configuration: SDKConfiguration)`

Initializes the SDK.

**Parameters:**
- `sdkKey: String` - Your SDK authentication key  
- `configuration: SDKConfiguration` - SDK configuration

**Usage:**
```swift
VideoAdSDK.shared.initialize(
    sdkKey: "sdk_key_12345",
    configuration: SDKConfiguration(
        enablePreloading: true,
        preloadLimit: 3
    )
)
```

##### `playAd(adUnitId: String, container: UIView, events: VideoAdEvents, config: AdPlaybackConfig) async -> AdResult`

Asynchronously plays a video ad.

**Parameters:**
- `adUnitId: String` - Ad placement identifier
- `container: UIView` - UIView to render the ad
- `events: VideoAdEvents` - Event callbacks (optional)
- `config: AdPlaybackConfig` - Playback configuration (optional)

**Returns:** `AdResult` - Success or failure result

**Usage:**
```swift
let result = await VideoAdSDK.shared.playAd(
    adUnitId: "native_feed_1",
    container: containerView,
    events: VideoAdEvents(
        onAdStarted: {
            print("Ad started")
        },
        onViewabilityChanged: { percentage in
            print("Viewability: \(percentage)%")
        },
        onCTAClicked: { url in
            print("CTA clicked: \(url)")
        }
    )
)

switch result {
case .success(let sessionId, let ad, let loadTime):
    print("Ad loaded successfully in \(loadTime)ms")
case .failure(let error, let message):
    print("Ad failed: \(error)")
}
```

##### `preloadAds(adUnitIds: [String], count: Int)`

Preloads ads for performance optimization.

**Usage:**
```swift
VideoAdSDK.shared.preloadAds(
    adUnitIds: ["feed_1", "feed_2", "feed_3"],
    count: 2
)
```

##### `updateUserProfile(targetingData: TargetingData)`

Updates user targeting data.

**Usage:**
```swift
VideoAdSDK.shared.updateUserProfile(
    targetingData: TargetingData(
        ageRange: "25-34",
        interests: ["gaming", "tech", "shopping"],
        location: "US",
        deviceType: .phone,
        timeOfDay: "evening"
    )
)
```

---

## Data Models

### SDKConfiguration

Configuration options for SDK initialization.

```kotlin
// Android
data class SDKConfiguration(
    val enablePreloading: Boolean = true,
    val preloadLimit: Int = 3,
    val enableAnalytics: Boolean = true,
    val timeoutMs: Long = 10000L,
    val retryCount: Int = 3,
    val enableDebugLogging: Boolean = false,
    val cacheMaxSizeMB: Int = 100,
    val targetFps: Int = 60
)
```

```swift
// iOS  
public struct SDKConfiguration {
    public let enablePreloading: Bool
    public let preloadLimit: Int
    public let enableAnalytics: Bool
    public let timeoutMs: TimeInterval
    public let retryCount: Int
    public let enableDebugLogging: Bool
    public let cacheMaxSizeMB: Int
    public let targetFps: Int
}
```

### AdPlaybackConfig

Per-ad playback configuration.

```kotlin
// Android
data class AdPlaybackConfig(
    val adUnitId: String,
    val autoPlay: Boolean = true,
    val muteInitially: Boolean = true,
    val preloadNext: Int = 3,
    val maxRetries: Int = 3,
    val timeoutMs: Long = 10000L,
    val enableGestures: Boolean = true
)
```

### TargetingData

User targeting information for ad selection.

```kotlin
data class TargetingData(
    val ageRange: String,                    // "18-24", "25-34", etc.
    val interests: List<String>,             // ["gaming", "shopping", ...]
    val location: String,                    // "US", "UK", etc.
    val deviceType: DeviceType,              // PHONE, TABLET, TV
    val timeOfDay: String                    // "morning", "evening", etc.
)
```

### VideoAd

Complete ad creative data.

```kotlin
data class VideoAd(
    val id: String,                          // Unique ad ID
    val videoUrl: String,                    // Video file URL
    val thumbnailUrl: String,                // Thumbnail image URL
    val duration: Long,                      // Duration in milliseconds
    val creatorBranding: CreatorBranding,    // Creator overlay info
    val ctaData: CTAData,                    // Call-to-action config
    val targetingData: TargetingData,        // Targeting information
    val bidData: BidData,                    // RTB bid information
    val trackingUrls: TrackingUrls           // Analytics URLs
)
```

### CreatorBranding

Creator branding overlay configuration.

```kotlin
data class CreatorBranding(
    val avatarUrl: String,                   // Creator avatar image URL
    val username: String,                    // Creator handle/username
    val verificationBadge: Boolean,          // Show verification badge
    val overlayPosition: OverlayPosition     // Position on screen
)
```

### CTAData

Call-to-action button configuration.

```kotlin
data class CTAData(
    val text: String,                        // Button text
    val backgroundColor: String,             // Hex color code
    val textColor: String,                   // Hex color code
    val actionUrl: String,                   // Destination URL
    val showAtTimestamp: Long,               // When to show (ms)
    val animationType: CTAAnimation,         // Animation type
    val displayDuration: Long                // How long to show (ms)
)
```

---

## Event System

### Android AdEvents

Comprehensive event callbacks for ad lifecycle.

```kotlin
data class AdEvents(
    val onAdLoaded: (() -> Unit)? = null,
    val onAdStarted: (() -> Unit)? = null,
    val onAdPaused: (() -> Unit)? = null,
    val onAdResumed: (() -> Unit)? = null,
    val onAdCompleted: (() -> Unit)? = null,
    val onAdError: ((AdError) -> Unit)? = null,
    val onViewabilityChanged: ((Int) -> Unit)? = null,
    val onCTAClicked: ((String) -> Unit)? = null,
    val onQuartileReached: ((Quartile) -> Unit)? = null
)
```

### iOS VideoAdEvents

```swift
public struct VideoAdEvents {
    public let onAdLoaded: (() -> Void)?
    public let onAdStarted: (() -> Void)?
    public let onAdPaused: (() -> Void)?
    public let onAdResumed: (() -> Void)?
    public let onAdCompleted: (() -> Void)?
    public let onAdError: ((AdError) -> Void)?
    public let onViewabilityChanged: ((Int) -> Void)?
    public let onCTAClicked: ((String) -> Void)?
    public let onQuartileReached: ((Quartile) -> Void)?
}
```

### Event Timing

Events are fired at specific milestones:

1. **onAdLoaded** - Ad creative downloaded and ready to play
2. **onAdStarted** - Video playback begins  
3. **onViewabilityChanged** - Progress updates (0-100%)
4. **onQuartileReached** - 25%, 50%, 75%, 100% milestones
5. **onCTAClicked** - User interacts with call-to-action
6. **onAdPaused/Resumed** - Playback state changes
7. **onAdCompleted** - Video reaches 100% completion
8. **onAdError** - Any error during loading or playback

---

## Performance Monitoring

### AdPerformanceMetrics

Comprehensive performance data for optimization.

```kotlin
data class AdPerformanceMetrics(
    val loadStartTime: Long,                 // Load start timestamp
    val loadEndTime: Long,                   // Load completion timestamp  
    val firstFrameTime: Long,                // First frame render timestamp
    val bufferingEvents: List<BufferingEvent>, // Buffering occurrences
    val frameDropCount: Int,                 // Dropped frames count
    val averageFps: Double,                  // Average FPS during playback
    val bitrateKbps: Int                     // Current video bitrate
)

data class BufferingEvent(
    val startTime: Long,                     // Buffering start time
    val endTime: Long,                       // Buffering end time
    val reason: String                       // Buffering cause
)
```

### Performance Targets

| Metric | Target | Monitoring |
|--------|---------|------------|
| Load Time | < 100ms | `loadEndTime - loadStartTime` |
| First Frame | < 200ms | `firstFrameTime - loadStartTime` |
| Frame Rate | 60fps | `averageFps` |
| Buffering | < 2% | `bufferingEvents.size` |

---

## Error Handling

### AdError Enum

```kotlin
enum class AdError {
    NETWORK_ERROR,           // Network connectivity issues
    PARSING_ERROR,           // JSON/data parsing errors
    PLAYBACK_ERROR,          // Video playback failures
    TIMEOUT_ERROR,           // Request timeout
    NO_INVENTORY,            // No ads available
    INVALID_AD_UNIT,         // Invalid ad unit ID
    SDK_NOT_INITIALIZED      // SDK not initialized (iOS only)
}
```

### AdResult Types

```kotlin
// Android
sealed class AdResult {
    data class Success(
        val sessionId: String,
        val ad: VideoAd,
        val loadTimeMs: Long
    ) : AdResult()
    
    data class Error(
        val error: AdError,
        val message: String?
    ) : AdResult()
}
```

```swift
// iOS
public enum AdResult {
    case success(sessionId: String, ad: VideoAd, loadTimeMs: TimeInterval)
    case failure(AdError, String?)
}
```

### Error Handling Best Practices

```kotlin
// Android
lifecycleScope.launch {
    val result = VideoAdSDK.playAd(adUnitId, container, events)
    
    when (result) {
        is AdResult.Success -> {
            // Ad loaded successfully
            val loadTime = result.loadTimeMs
            if (loadTime > 1000) {
                // Log slow load for optimization
                analytics.track("slow_ad_load", mapOf("loadTime" to loadTime))
            }
        }
        
        is AdResult.Error -> {
            // Handle specific error types
            when (result.error) {
                AdError.NETWORK_ERROR -> {
                    // Show network error message
                    showErrorMessage("Please check your internet connection")
                }
                AdError.NO_INVENTORY -> {
                    // Show alternative content
                    showFallbackContent()
                }
                else -> {
                    // Generic error handling
                    analytics.track("ad_error", mapOf("error" to result.error.name))
                }
            }
        }
    }
}
```

---

## Best Practices

### 1. SDK Initialization

**✅ Do:**
```kotlin
// Initialize in Application.onCreate()
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        VideoAdSDK.initialize(this, sdkKey, config)
    }
}
```

**❌ Don't:**
```kotlin
// Don't initialize in Activity.onCreate() repeatedly
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        VideoAdSDK.initialize(...) // Wrong - will be called multiple times
    }
}
```

### 2. Lifecycle Management

**✅ Do:**
```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Register lifecycle observer
        lifecycle.addObserver(VideoAdSDK)
    }
}
```

**✅ iOS:**
```swift
struct MyApp: App {
    var body: some Scene {
        WindowGroup {
            ContentView()
                .onReceive(NotificationCenter.default.publisher(for: UIApplication.didEnterBackgroundNotification)) { _ in
                    VideoAdSDK.shared.pauseAllAds()
                }
                .onReceive(NotificationCenter.default.publisher(for: UIApplication.willEnterForegroundNotification)) { _ in
                    VideoAdSDK.shared.resumeAllAds()
                }
        }
    }
}
```

### 3. Performance Optimization

**✅ Preload ads:**
```kotlin
// Preload in advance for 95ms load times
VideoAdSDK.preloadAds(
    adUnitIds = upcomingAdUnits,
    count = 3
)
```

**✅ Monitor performance:**
```kotlin
val metrics = VideoAdSDK.getAdMetrics(sessionId)
if (metrics?.loadEndTime - metrics?.loadStartTime > 1000) {
    // Investigate slow loading
    analytics.track("performance_issue", mapOf(
        "loadTime" to (metrics.loadEndTime - metrics.loadStartTime),
        "fps" to metrics.averageFps
    ))
}
```

### 4. Error Resilience  

**✅ Implement fallbacks:**
```kotlin
when (result.error) {
    AdError.NO_INVENTORY -> showAlternativeContent()
    AdError.NETWORK_ERROR -> showOfflineMode()
    else -> showGenericError()
}
```

### 5. User Experience

**✅ Handle CTA clicks:**
```kotlin
AdEvents(
    onCTAClicked = { url ->
        // Open in custom tabs for better UX
        openCustomTab(url)
    }
)
```

**✅ Track user engagement:**
```kotlin
AdEvents(
    onViewabilityChanged = { percentage ->
        when (percentage) {
            25, 50, 75, 100 -> {
                analytics.track("ad_quartile", mapOf(
                    "quartile" to percentage,
                    "adUnitId" to adUnitId
                ))
            }
        }
    }
)
```

---

## Migration Guide

### From ExoPlayer Direct Usage

If migrating from direct ExoPlayer usage:

**Before:**
```kotlin
val player = ExoPlayer.Builder(context).build()
val playerView = PlayerView(context)
playerView.player = player
player.setMediaItem(MediaItem.fromUri(videoUrl))
player.prepare()
player.play()
```

**After:**
```kotlin
VideoAdSDK.playAd(
    adUnitId = "native_feed_1",
    container = parentContainer,
    events = AdEvents(
        onAdStarted = { /* player.play() equivalent */ }
    )
)
```

### From AVPlayer Direct Usage  

**Before:**
```swift
let player = AVPlayer(url: videoURL)
let playerLayer = AVPlayerLayer(player: player)
view.layer.addSublayer(playerLayer)
player.play()
```

**After:**
```swift
await VideoAdSDK.shared.playAd(
    adUnitId: "native_feed_1",
    container: containerView,
    events: VideoAdEvents(
        onAdStarted: { /* player.play() equivalent */ }
    )
)
```

---

## Support & Resources

- **Full Documentation**: [docs.tikvid.com/sdk](https://docs.tikvid.com/sdk)
- **API Reference**: [api.tikvid.com](https://api.tikvid.com)
- **GitHub Repository**: [github.com/tikvid/video-ads-sdk](https://github.com/tikvid/video-ads-sdk)
- **Support Email**: sdk-support@tikvid.com
- **Slack Community**: [tikvid-sdk.slack.com](https://tikvid-sdk.slack.com)