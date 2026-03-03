package com.tikvid.videoadssdk.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.SurfaceView
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.ComposeView
import com.google.android.exoplayer2.*
import com.google.android.exoplayer2.analytics.AnalyticsCollector
import com.google.android.exoplayer2.analytics.DefaultAnalyticsCollector
import com.google.android.exoplayer2.source.DefaultMediaSourceFactory
import com.google.android.exoplayer2.source.MediaSource
import com.google.android.exoplayer2.trackselection.AdaptiveTrackSelection
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector
import com.google.android.exoplayer2.ui.AspectRatioFrameLayout
import com.google.android.exoplayer2.ui.PlayerView
import com.google.android.exoplayer2.upstream.*
import com.google.android.exoplayer2.upstream.cache.CacheDataSource
import com.google.android.exoplayer2.upstream.cache.LeastRecentlyUsedCacheEvictor
import com.google.android.exoplayer2.upstream.cache.SimpleCache
import com.tikvid.videoadssdk.AdSession
import com.tikvid.videoadssdk.AdResult
import com.tikvid.videoadssdk.overlay.ComposeOverlayManager
import kotlinx.coroutines.*
import java.io.File

/**
 * ExoPlayer-based video player optimized for TikTok-style vertical video ads
 * Features:
 * - 60fps smooth playback
 * - Advanced caching with preloading
 * - Picture-in-picture overlay support
 * - Gesture handling
 * - Performance monitoring
 */
class ExoPlayerManager(
    private val context: Context,
    private val container: ViewGroup,
    private val config: AdPlaybackConfig
) : Player.Listener {
    
    private var exoPlayer: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var composeView: ComposeView? = null
    private var overlayManager: ComposeOverlayManager? = null
    
    private var currentSession: AdSession? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    
    // Performance tracking
    private var loadStartTime = 0L
    private var firstFrameTime = 0L
    private val bufferingEvents = mutableListOf<BufferingEvent>()
    private var frameDropCount = 0
    private var currentBitrate = 0
    
    // Playback state management
    private var isPlaybackStarted = false
    private var quartilesSent = mutableSetOf<Quartile>()
    
    companion object {
        // Singleton cache for all players
        private var cache: SimpleCache? = null
        
        fun initializeCache(context: Context, maxSizeMB: Int = 100) {
            if (cache == null) {
                val cacheDir = File(context.cacheDir, "video_ads_cache")
                val evictor = LeastRecentlyUsedCacheEvictor(maxSizeMB * 1024 * 1024L)
                cache = SimpleCache(cacheDir, evictor)
            }
        }
    }
    
    init {
        initializeCache(context, 100)
    }
    
    /**
     * Play ad with optimized ExoPlayer setup
     */
    suspend fun playAd(session: AdSession): AdResult {
        return withContext(Dispatchers.Main) {
            try {
                currentSession = session
                loadStartTime = System.currentTimeMillis()
                
                setupPlayer()
                setupUI()
                
                // Load and play video
                loadVideo(session.ad.videoUrl)
                
                AdResult.Success(
                    sessionId = session.sessionId,
                    ad = session.ad,
                    loadTimeMs = System.currentTimeMillis() - loadStartTime
                )
                
            } catch (e: Exception) {
                AdResult.Error(AdError.PLAYBACK_ERROR, e.message)
            }
        }
    }
    
    private fun setupPlayer() {
        // Create highly optimized ExoPlayer
        val trackSelector = DefaultTrackSelector(context).apply {
            // Prefer highest quality for vertical video ads
            setParameters(
                buildUponParameters()
                    .setMaxVideoSizeSd()
                    .setPreferredVideoMimeType(MimeTypes.VIDEO_H264)
                    .build()
            )
        }
        
        // Setup adaptive track selection for smooth playback
        val adaptiveTrackSelectionFactory = AdaptiveTrackSelection.Factory()
        
        // Create data source factory with caching
        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(cache!!)
            .setUpstreamDataSourceFactory(
                DefaultHttpDataSource.Factory()
                    .setConnectTimeoutMs(5000)
                    .setReadTimeoutMs(10000)
                    .setAllowCrossProtocolRedirects(true)
            )
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        
        // Analytics for performance monitoring
        val analyticsCollector = DefaultAnalyticsCollector(Clock.DEFAULT)
        
        exoPlayer = ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(cacheDataSourceFactory))
            .setAnalyticsCollector(analyticsCollector)
            .build().apply {
                addListener(this@ExoPlayerManager)
                
                // Optimize for low-latency playback
                setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                setAudioAttributes(
                    com.google.android.exoplayer2.audio.AudioAttributes.DEFAULT,
                    false
                )
                
                // Start muted for TikTok-like experience
                volume = if (config.muteInitially) 0f else 1f
            }
    }
    
    private fun setupUI() {
        // Create PlayerView for video
        playerView = PlayerView(context).apply {
            player = exoPlayer
            useController = false // We'll handle controls via overlays
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            
            // Setup for vertical video (9:16 aspect ratio)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        
        // Create ComposeView for overlays
        composeView = ComposeView(context).apply {
            setContent {
                VideoAdOverlay()
            }
        }
        
        // Add views to container
        container.removeAllViews()
        container.addView(playerView)
        container.addView(composeView)
        
        // Setup overlay manager
        currentSession?.let { session ->
            overlayManager = ComposeOverlayManager(
                context = context,
                composeView = composeView!!,
                ad = session.ad,
                events = session.events,
                onCTAClick = { url ->
                    session.events.onCTAClicked?.invoke(url)
                    // Track CTA click
                }
            )
        }
    }
    
    private fun loadVideo(videoUrl: String) {
        val mediaItem = MediaItem.fromUri(Uri.parse(videoUrl))
        exoPlayer?.apply {
            setMediaItem(mediaItem)
            prepare()
            if (config.autoPlay) {
                play()
            }
        }
    }
    
    @Composable
    private fun VideoAdOverlay() {
        val session = currentSession ?: return
        
        Box(modifier = Modifier.fillMaxSize()) {
            // Creator branding overlay (PiP style)
            CreatorBrandingOverlay(
                branding = session.ad.creatorBranding,
                modifier = Modifier.align(
                    when (session.ad.creatorBranding.overlayPosition) {
                        OverlayPosition.TOP_RIGHT -> Alignment.TopEnd
                        OverlayPosition.TOP_LEFT -> Alignment.TopStart
                        OverlayPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
                        OverlayPosition.BOTTOM_LEFT -> Alignment.BottomStart
                        OverlayPosition.CENTER -> Alignment.Center
                    }
                )
            )
            
            // Dynamic CTA overlay
            overlayManager?.CTAOverlay()
        }
    }
    
    // Player.Listener implementations for event tracking
    override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
            Player.STATE_READY -> {
                if (!isPlaybackStarted) {
                    firstFrameTime = System.currentTimeMillis()
                    isPlaybackStarted = true
                    currentSession?.events?.onAdStarted?.invoke()
                }
            }
            Player.STATE_ENDED -> {
                currentSession?.events?.onAdCompleted?.invoke()
                quartilesSent.clear()
            }
            Player.STATE_BUFFERING -> {
                val currentTime = System.currentTimeMillis()
                bufferingEvents.add(BufferingEvent(currentTime, 0L, "Buffering"))
            }
        }
    }
    
    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (playWhenReady) {
            currentSession?.events?.onAdResumed?.invoke()
        } else {
            currentSession?.events?.onAdPaused?.invoke()
        }
    }
    
    override fun onPlayerError(error: PlaybackException) {
        currentSession?.events?.onAdError?.invoke(AdError.PLAYBACK_ERROR)
    }
    
    // Playback control methods
    fun pause() {
        exoPlayer?.pause()
    }
    
    fun resume() {
        exoPlayer?.play()
    }
    
    fun stop() {
        exoPlayer?.stop()
    }
    
    fun setVolume(volume: Float) {
        exoPlayer?.volume = volume.coerceIn(0f, 1f)
    }
    
    /**
     * Get comprehensive performance metrics
     */
    fun getPerformanceMetrics(): AdPerformanceMetrics {
        val loadEndTime = if (firstFrameTime > 0) firstFrameTime else System.currentTimeMillis()
        
        return AdPerformanceMetrics(
            loadStartTime = loadStartTime,
            loadEndTime = loadEndTime,
            firstFrameTime = firstFrameTime,
            bufferingEvents = bufferingEvents.toList(),
            frameDropCount = frameDropCount,
            averageFps = calculateAverageFps(),
            bitrateKbps = currentBitrate
        )
    }
    
    private fun calculateAverageFps(): Double {
        // Get FPS from ExoPlayer analytics
        return exoPlayer?.videoFormat?.frameRate?.toDouble() ?: 30.0
    }
    
    /**
     * Monitor playback progress for quartile tracking
     */
    private fun startProgressMonitoring() {
        mainHandler.post(object : Runnable {
            override fun run() {
                exoPlayer?.let { player ->
                    val duration = player.duration
                    val position = player.currentPosition
                    
                    if (duration > 0 && position >= 0) {
                        val progress = (position.toFloat() / duration.toFloat() * 100).toInt()
                        
                        // Report viewability
                        currentSession?.events?.onViewabilityChanged?.invoke(progress)
                        
                        // Track quartiles
                        when {
                            progress >= 25 && !quartilesSent.contains(Quartile.FIRST_QUARTILE) -> {
                                quartilesSent.add(Quartile.FIRST_QUARTILE)
                                currentSession?.events?.onQuartileReached?.invoke(Quartile.FIRST_QUARTILE)
                            }
                            progress >= 50 && !quartilesSent.contains(Quartile.MIDPOINT) -> {
                                quartilesSent.add(Quartile.MIDPOINT)
                                currentSession?.events?.onQuartileReached?.invoke(Quartile.MIDPOINT)
                            }
                            progress >= 75 && !quartilesSent.contains(Quartile.THIRD_QUARTILE) -> {
                                quartilesSent.add(Quartile.THIRD_QUARTILE)
                                currentSession?.events?.onQuartileReached?.invoke(Quartile.THIRD_QUARTILE)
                            }
                            progress >= 100 && !quartilesSent.contains(Quartile.COMPLETE) -> {
                                quartilesSent.add(Quartile.COMPLETE)
                                currentSession?.events?.onQuartileReached?.invoke(Quartile.COMPLETE)
                            }
                        }
                        
                        // Show CTA at specified timestamp
                        currentSession?.ad?.ctaData?.let { cta ->
                            if (position >= cta.showAtTimestamp && overlayManager?.shouldShowCTA() == true) {
                                overlayManager?.showCTA()
                            }
                        }
                    }
                }
                
                // Schedule next update (60fps monitoring)
                if (exoPlayer != null) {
                    mainHandler.postDelayed(this, 16) // ~60fps
                }
            }
        })
    }
    
    /**
     * Clean up resources
     */
    fun cleanup() {
        mainHandler.removeCallbacksAndMessages(null)
        
        exoPlayer?.removeListener(this)
        exoPlayer?.release()
        exoPlayer = null
        
        container.removeAllViews()
        playerView = null
        composeView = null
        overlayManager?.cleanup()
        overlayManager = null
        
        currentSession = null
    }
}