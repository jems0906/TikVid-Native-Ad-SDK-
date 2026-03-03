package com.tikvid.videoadssdk.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.tikvid.videoadssdk.*
import kotlinx.coroutines.launch

/**
 * TikVid Native Video Ad SDK - Android Example
 * 
 * Demonstrates integration of the TikVid Video Ad SDK in an Android app
 * with TikTok-style vertical video feed implementation using Jetpack Compose.
 * 
 * Features showcased:
 * - SDK initialization and lifecycle management
 * - Vertical video feed with smooth scrolling
 * - Event handling for viewability and CTA interactions
 * - Performance optimization with preloading
 * 
 * @version 1.0.0
 * @since March 2026
 */
 * Example Android app demonstrating TikVid VideoAdSDK integration
 * 
 * Shows:
 * - SDK initialization
 * - TikTok-style feed with video ads
 * - Event handling
 * - Performance monitoring
 */
class MainActivity : ComponentActivity() {
    
    private val exampleAdUnits = listOf(
        "native_feed_1",
        "native_feed_2", 
        "native_feed_3",
        "native_feed_4",
        "native_feed_5"
    )
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize VideoAdSDK
        VideoAdSDK.initialize(
            context = this,
            sdkKey = "demo_sdk_key_12345",
            config = SDKConfiguration(
                enablePreloading = true,
                preloadLimit = 3,
                enableAnalytics = true,
                enableDebugLogging = true,
                targetFps = 60
            )
        )
        
        // Register lifecycle observer
        lifecycle.addObserver(VideoAdSDK)
        
        setContent {
            VideoAdSDKDemoTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    TikTokStyleFeed()
                }
            }
        }
    }
    
    @Composable
    fun TikTokStyleFeed() {
        var feedItems by remember { mutableStateOf(generateFeedItems()) }
        
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            items(feedItems) { item ->
                when (item) {
                    is FeedItem.VideoAd -> {
                        VideoAdItem(
                            adUnitId = item.adUnitId,
                            modifier = Modifier.fillParentMaxSize()
                        )
                    }
                    is FeedItem.Content -> {
                        ContentItem(
                            content = item,
                            modifier = Modifier.fillParentMaxSize()
                        )
                    }
                }
            }
        }
        
        // Preload ads for better performance
        LaunchedEffect(Unit) {
            VideoAdSDK.preloadAds(exampleAdUnits, 3)
        }
    }
    
    @Composable
    fun VideoAdItem(
        adUnitId: String,
        modifier: Modifier = Modifier
    ) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        
        var adSessionId by remember { mutableStateOf<String?>(null) }
        var loadTimeMs by remember { mutableStateOf(0L) }
        var viewabilityPercentage by remember { mutableStateOf(0) }
        var errorMessage by remember { mutableStateOf<String?>(null) }
        
        Box(modifier = modifier) {
            AndroidView(
                factory = { context ->
                    android.widget.FrameLayout(context).apply {
                        layoutParams = android.view.ViewGroup.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) { container ->
                // Play ad when view is created/updated
                scope.launch {
                    try {
                        val result = VideoAdSDK.playAd(
                            adUnitId = adUnitId,
                            container = container,
                            events = AdEvents(
                                onAdLoaded = {
                                    println("✅ Ad loaded for unit: $adUnitId")
                                },
                                onAdStarted = {
                                    println("▶️ Ad started for unit: $adUnitId")
                                },
                                onAdError = { error ->
                                    errorMessage = "Ad error: $error"
                                    println("❌ Ad error for unit $adUnitId: $error")
                                },
                                onViewabilityChanged = { percentage ->
                                    viewabilityPercentage = percentage
                                    if (percentage == 100) {
                                        println("👁️ Ad 100% viewed: $adUnitId")
                                    }
                                },
                                onCTAClicked = { url ->
                                    println("🖱️ CTA clicked: $url")
                                    // Open URL in browser or handle custom action
                                },
                                onQuartileReached = { quartile ->
                                    println("📊 Quartile reached: $quartile for ad $adUnitId")
                                }
                            )
                        )
                        
                        when (result) {
                            is AdResult.Success -> {
                                adSessionId = result.sessionId
                                loadTimeMs = result.loadTimeMs
                                println("🚀 Ad success: ${result.sessionId}, Load time: ${result.loadTimeMs}ms")
                            }
                            is AdResult.Error -> {
                                errorMessage = result.message
                                println("💥 Ad failed: ${result.error} - ${result.message}")
                            }
                        }
                        
                    } catch (e: Exception) {
                        errorMessage = e.message
                        println("🔥 Exception loading ad: $e")
                    }
                }
            }
            
            // Debug overlay
            if (VideoAdSDK.configurationManager.isDebugLoggingEnabled()) {
                DebugOverlay(
                    adUnitId = adUnitId,
                    loadTimeMs = loadTimeMs,
                    viewability = viewabilityPercentage,
                    sessionId = adSessionId,
                    error = errorMessage,
                    modifier = Modifier.align(Alignment.TopStart)
                )
            }
        }
    }
    
    @Composable
    fun ContentItem(
        content: FeedItem.Content,
        modifier: Modifier = Modifier
    ) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = content.title,
                        style = MaterialTheme.typography.headlineMedium
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = content.description,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Button(
                        onClick = { 
                            // Handle content interaction
                            println("Content clicked: ${content.title}")
                        }
                    ) {
                        Text("Learn More")
                    }
                }
            }
        }
    }
    
    @Composable
    fun DebugOverlay(
        adUnitId: String,
        loadTimeMs: Long,
        viewability: Int,
        sessionId: String?,
        error: String?,
        modifier: Modifier = Modifier
    ) {
        Card(
            modifier = modifier.padding(8.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
            )
        ) {
            Column(
                modifier = Modifier.padding(8.dp)
            ) {
                Text(
                    text = "Debug Info",
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = "Unit: $adUnitId",
                    style = MaterialTheme.typography.bodySmall
                )
                if (loadTimeMs > 0) {
                    Text(
                        text = "Load: ${loadTimeMs}ms",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (viewability > 0) {
                    Text(
                        text = "View: $viewability%",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                sessionId?.let {
                    Text(
                        text = "Session: ${it.take(8)}...",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                error?.let {
                    Text(
                        text = "Error: $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
    
    private fun generateFeedItems(): List<FeedItem> {
        return listOf(
            FeedItem.Content(
                title = "Welcome to TikVid SDK Demo",
                description = "This demonstrates TikTok-style video ads with native content integration."
            ),
            FeedItem.VideoAd("native_feed_1"),
            FeedItem.Content(
                title = "Performance Optimized",
                description = "Ads load in under 95ms with intelligent preloading and caching."
            ),
            FeedItem.VideoAd("native_feed_2"),
            FeedItem.Content(
                title = "Real-Time Bidding",
                description = "Mock RTB selects highest CPM ads based on user segments."
            ),
            FeedItem.VideoAd("native_feed_3"),
            FeedItem.Content(
                title = "Advanced Analytics",
                description = "Track all ad events with precise timestamps and attribution."
            ),
            FeedItem.VideoAd("native_feed_4"),
            FeedItem.Content(
                title = "Native Experience",
                description = "Video ads blend seamlessly with your app's content flow."
            ),
            FeedItem.VideoAd("native_feed_5")
        )
    }
    
    override fun onDestroy() {
        super.onDestroy()
        VideoAdSDK.cleanup()
    }
}

// Feed item types
sealed class FeedItem {
    data class VideoAd(val adUnitId: String) : FeedItem()
    data class Content(val title: String, val description: String) : FeedItem()
}

// Theme for the demo app
@Composable
fun VideoAdSDKDemoTheme(
    darkTheme: Boolean = false, // You can make this dynamic
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        darkTheme -> darkColorScheme()
        else -> lightColorScheme()
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}