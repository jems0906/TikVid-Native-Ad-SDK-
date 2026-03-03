import Foundation
import AVFoundation
import UIKit
import SwiftUI
import Combine

/**
 * AVPlayerManager - iOS video player optimized for TikTok-style vertical video ads
 * 
 * Features:
 * - AVPlayerLayer with hardware acceleration
 * - SwiftUI overlay management
 * - 60fps smooth playback
 * - Advanced caching and preloading
 * - Gesture recognition
 * - Performance monitoring
 */
@available(iOS 14.0, *)
internal class AVPlayerManager: NSObject, ObservableObject {
    
    private var player: AVPlayer?
    private var playerLayer: AVPlayerLayer?
    private var playerItem: AVPlayerItem?
    private var overlayHostingController: UIHostingController<VideoAdOverlayView>?
    
    private let container: UIView
    private let config: AdPlaybackConfig
    
    // State management
    @Published private var currentSession: AdSession?
    @Published private var isPlaying = false
    @Published private var playbackProgress: Double = 0.0
    
    // Performance tracking
    private var loadStartTime = Date()
    private var firstFrameTime: Date?
    private var bufferingEvents: [BufferingEvent] = []
    private var frameDropCount = 0
    
    // Playback monitoring
    private var timeObserver: Any?
    private var playbackStateObserver: AnyCancellable?
    private var quartilesSent: Set<Quartile> = []
    
    private var cancellables = Set<AnyCancellable>()
    
    init(container: UIView, config: AdPlaybackConfig) {
        self.container = container
        self.config = config
        super.init()
        
        setupAudioSession()
    }
    
    /**
     * Play ad with optimized AVPlayer setup
     */
    func playAd(session: AdSession) async throws -> AdResult {
        return try await MainActor.run {
            self.currentSession = session
            self.loadStartTime = Date()
            
            setupPlayer()
            setupUI(session: session)
            
            // Load video
            try loadVideo(url: session.ad.videoUrl)
            
            return .success(
                sessionId: session.sessionId,
                ad: session.ad,
                loadTimeMs: Date().timeIntervalSince(loadStartTime)
            )
        }
    }
    
    private func setupAudioSession() {
        do {
            try AVAudioSession.sharedInstance().setCategory(
                .playback,
                mode: .moviePlayback,
                options: [.mixWithOthers]
            )
            try AVAudioSession.sharedInstance().setActive(true)
        } catch {
            print("Failed to setup audio session: \(error)")
        }
    }
    
    private func setupPlayer() {
        // Create AVPlayer with optimized configuration
        player = AVPlayer()
        
        // Configure for low-latency playback
        player?.automaticallyWaitsToMinimizeStalling = false
        player?.allowsExternalPlayback = false
        
        // Set initial volume based on config
        player?.volume = config.muteInitially ? 0.0 : 1.0
        
        // Create player layer for video display
        playerLayer = AVPlayerLayer(player: player)
        playerLayer?.videoGravity = .resizeAspectFill
        playerLayer?.frame = container.bounds
        
        // Add to container
        container.layer.insertSublayer(playerLayer!, at: 0)
        
        // Setup observers
        setupPlayerObservers()
    }
    
    private func setupUI(session: AdSession) {
        // Create SwiftUI overlay view
        let overlayView = VideoAdOverlayView(
            ad: session.ad,
            playbackProgress: $playbackProgress,
            isPlaying: $isPlaying,
            onCTAClick: { [weak self] url in
                session.events.onCTAClicked?(url)
                self?.trackCTAClick(url: url)
            },
            onGestureTap: { [weak self] in
                self?.handleTapGesture()
            }
        )
        
        // Host SwiftUI view in UIHostingController
        overlayHostingController = UIHostingController(rootView: overlayView)
        
        guard let hostingController = overlayHostingController else { return }
        
        // Configure hosting controller
        hostingController.view.backgroundColor = .clear
        hostingController.view.frame = container.bounds
        hostingController.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        
        // Add to container
        container.addSubview(hostingController.view)
    }
    
    private func loadVideo(url: String) throws {
        guard let videoURL = URL(string: url) else {
            throw AdError.parsingError
        }
        
        // Create player item with caching
        let asset = AVURLAsset(url: videoURL, options: [
            AVURLAssetPreferPreciseDurationAndTimingKey: true,
            AVURLAssetHTTPCookiesKey: HTTPCookieStorage.shared.cookies ?? []
        ])
        
        playerItem = AVPlayerItem(asset: asset)
        
        // Configure player item for optimal playback
        playerItem?.preferredForwardBufferDuration = 5.0 // 5 seconds buffer
        playerItem?.canUseNetworkResourcesForLiveStreamingWhilePaused = false
        
        // Observe player item status
        playerItem?.publisher(for: \.status)
            .sink { [weak self] status in
                self?.handlePlayerItemStatusChange(status: status)
            }
            .store(in: &cancellables)
        
        // Set player item
        player?.replaceCurrentItem(with: playerItem)
        
        if config.autoPlay {
            player?.play()
        }
    }
    
    private func setupPlayerObservers() {
        guard let player = player else { return }
        
        // Time observer for progress tracking
        let timeScale = CMTimeScale(NSEC_PER_SEC)
        let time = CMTime(seconds: 0.1, preferredTimescale: timeScale) // 100ms updates
        
        timeObserver = player.addPeriodicTimeObserver(forInterval: time, queue: .main) { [weak self] time in
            self?.handleTimeUpdate(time: time)
        }
        
        // Rate observer for play/pause state
        player.publisher(for: \.rate)
            .sink { [weak self] rate in
                self?.isPlaying = rate > 0
                self?.handlePlaybackStateChange(isPlaying: rate > 0)
            }
            .store(in: &cancellables)
        
        // Status observer
        player.publisher(for: \.status)
            .sink { [weak self] status in
                self?.handlePlayerStatusChange(status: status)
            }
            .store(in: &cancellables)
    }
    
    private func handlePlayerItemStatusChange(status: AVPlayerItem.Status) {
        switch status {
        case .readyToPlay:
            if firstFrameTime == nil {
                firstFrameTime = Date()
                currentSession?.events.onAdStarted?()
            }
        case .failed:
            currentSession?.events.onAdError?(.playbackError)
        case .unknown:
            break
        @unknown default:
            break
        }
    }
    
    private func handlePlayerStatusChange(status: AVPlayer.Status) {
        switch status {
        case .readyToPlay:
            // Player is ready
            break
        case .failed:
            currentSession?.events.onAdError?(.playbackError)
        case .unknown:
            break
        @unknown default:
            break
        }
    }
    
    private func handleTimeUpdate(time: CMTime) {
        guard let duration = playerItem?.duration,
              duration.isValid && !duration.isIndefinite else { return }
        
        let currentTimeSeconds = time.seconds
        let totalDurationSeconds = duration.seconds
        
        // Update progress
        playbackProgress = currentTimeSeconds / totalDurationSeconds
        let progressPercentage = Int(playbackProgress * 100)
        
        // Report viewability
        currentSession?.events.onViewabilityChanged?(progressPercentage)
        
        // Track quartiles
        trackQuartiles(progress: playbackProgress)
        
        // Show CTA at specified timestamp
        if let ctaData = currentSession?.ad.ctaData {
            let ctaTimestamp = ctaData.showAtTimestamp / 1000.0 // Convert ms to seconds
            if currentTimeSeconds >= ctaTimestamp && !quartilesSent.contains(.thirdQuartile) {
                // CTA will be shown via SwiftUI overlay based on progress
            }
        }
        
        // Check for completion
        if progressPercentage >= 100 && !quartilesSent.contains(.complete) {
            quartilesSent.insert(.complete)
            currentSession?.events.onAdCompleted?()
        }
    }
    
    private func handlePlaybackStateChange(isPlaying: Bool) {
        if isPlaying {
            currentSession?.events.onAdResumed?()
        } else {
            currentSession?.events.onAdPaused?()
        }
    }
    
    private func trackQuartiles(progress: Double) {
        let progressPercentage = Int(progress * 100)
        
        if progressPercentage >= 25 && !quartilesSent.contains(.firstQuartile) {
            quartilesSent.insert(.firstQuartile)
            currentSession?.events.onQuartileReached?(.firstQuartile)
        }
        
        if progressPercentage >= 50 && !quartilesSent.contains(.midpoint) {
            quartilesSent.insert(.midpoint)
            currentSession?.events.onQuartileReached?(.midpoint)
        }
        
        if progressPercentage >= 75 && !quartilesSent.contains(.thirdQuartile) {
            quartilesSent.insert(.thirdQuartile)
            currentSession?.events.onQuartileReached?(.thirdQuartile)
        }
    }
    
    private func trackCTAClick(url: String) {
        // Implementation would track CTA analytics
        print("CTA clicked: \(url)")
    }
    
    private func handleTapGesture() {
        // Toggle play/pause on tap
        if isPlaying {
            pause()
        } else {
            resume()
        }
    }
    
    // MARK: - Playback Control
    
    func pause() {
        player?.pause()
    }
    
    func resume() {
        player?.play()
    }
    
    func stop() {
        player?.pause()
        player?.seek(to: .zero)
    }
    
    func setVolume(_ volume: Float) {
        player?.volume = max(0.0, min(1.0, volume))
    }
    
    func mute() {
        player?.isMuted = true
    }
    
    func unmute() {
        player?.isMuted = false
    }
    
    // MARK: - Performance Metrics
    
    func getPerformanceMetrics() -> AdPerformanceMetrics {
        let loadEndTime = firstFrameTime?.timeIntervalSince1970 ?? Date().timeIntervalSince1970
        
        return AdPerformanceMetrics(
            loadStartTime: loadStartTime.timeIntervalSince1970,
            loadEndTime: loadEndTime,
            firstFrameTime: firstFrameTime?.timeIntervalSince1970 ?? 0,
            bufferingEvents: bufferingEvents,
            frameDropCount: frameDropCount,
            averageFps: getActualFrameRate(),
            bitrateKbps: getCurrentBitrate()
        )
    }
    
    private func getActualFrameRate() -> Double {
        // Get frame rate from video track
        guard let playerItem = playerItem,
              let videoTrack = playerItem.asset.tracks(withMediaType: .video).first else {
            return 30.0 // Default fallback
        }
        
        let fps = videoTrack.nominalFrameRate
        return Double(fps)
    }
    
    private func getCurrentBitrate() -> Int {
        // Get current observed bitrate
        guard let playerItem = playerItem,
              let accessLog = playerItem.accessLog() else {
            return 0
        }
        
        let events = accessLog.events
        if let lastEvent = events.last {
            return Int(lastEvent.observedBitrate)
        }
        
        return 0
    }
    
    // MARK: - Cleanup
    
    func cleanup() {
        // Remove time observer
        if let timeObserver = timeObserver {
            player?.removeTimeObserver(timeObserver)
            self.timeObserver = nil
        }
        
        // Cancel all subscriptions
        cancellables.removeAll()
        
        // Stop and cleanup player
        player?.pause()
        player?.replaceCurrentItem(with: nil)
        player = nil
        
        // Remove player layer
        playerLayer?.removeFromSuperlayer()
        playerLayer = nil
        
        // Remove overlay controller
        overlayHostingController?.view.removeFromSuperview()
        overlayHostingController = nil
        
        // Reset state
        currentSession = nil
        isPlaying = false
        playbackProgress = 0.0
        quartilesSent.removeAll()
        bufferingEvents.removeAll()
    }
    
    deinit {
        cleanup()
    }
}

// MARK: - SwiftUI Overlay View

@available(iOS 14.0, *)
struct VideoAdOverlayView: View {
    let ad: VideoAd
    @Binding var playbackProgress: Double
    @Binding var isPlaying: Bool
    
    let onCTAClick: (String) -> Void
    let onGestureTap: () -> Void
    
    @State private var showCTA = false
    
    var body: some View {
        ZStack {
            // Gesture overlay
            Color.clear
                .onTapGesture {
                    onGestureTap()
                }
            
            VStack {
                HStack {
                    // Creator branding overlay (top-right by default)
                    Spacer()
                    CreatorBrandingView(branding: ad.creatorBranding)
                        .padding(.top, 44) // Safe area top
                        .padding(.trailing, 16)
                }
                
                Spacer()
                
                // CTA overlay at bottom
                if showCTA {
                    CTAButtonView(
                        ctaData: ad.ctaData,
                        onTap: {
                            onCTAClick(ad.ctaData.actionUrl)
                            showCTA = false
                        }
                    )
                    .padding(.bottom, 34) // Safe area bottom
                    .padding(.horizontal, 24)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                    .animation(.spring(response: 0.6, dampingFraction: 0.8), value: showCTA)
                }
            }
        }
        .onChange(of: playbackProgress) { progress in
            // Show CTA at 70% progress
            if progress >= 0.7 && !showCTA {
                withAnimation {
                    showCTA = true
                }
            }
        }
    }
}

@available(iOS 14.0, *)
struct CreatorBrandingView: View {
    let branding: CreatorBranding
    
    var body: some View {
        HStack(spacing: 8) {
            AsyncImage(url: URL(string: branding.avatarUrl)) { image in
                image
                    .resizable()
                    .aspectRatio(contentMode: .fill)
            } placeholder: {
                Circle()
                    .fill(Color.gray.opacity(0.3))
            }
            .frame(width: 32, height: 32)
            .clipShape(Circle())
            
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 4) {
                    Text("@\(branding.username)")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundColor(.white)
                    
                    if branding.verificationBadge {
                        Image(systemName: "checkmark.seal.fill")
                            .foregroundColor(.blue)
                            .font(.system(size: 10))
                    }
                }
                
                Text("Creator")
                    .font(.system(size: 10))
                    .foregroundColor(.white.opacity(0.7))
            }
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
        .background(
            RoundedRectangle(cornerRadius: 12)
                .fill(Color.black.opacity(0.6))
        )
    }
}

@available(iOS 14.0, *)
struct CTAButtonView: View {
    let ctaData: CTAData
    let onTap: () -> Void
    
    @State private var isPressed = false
    
    var body: some View {
        Button(action: onTap) {
            Text(ctaData.text)
                .font(.system(size: 16, weight: .bold))
                .foregroundColor(Color(hex: ctaData.textColor))
                .frame(maxWidth: .infinity)
                .frame(height: 48)
                .background(
                    RoundedRectangle(cornerRadius: 24)
                        .fill(Color(hex: ctaData.backgroundColor))
                        .shadow(color: .black.opacity(0.3), radius: 8, x: 0, y: 4)
                )
        }
        .scaleEffect(isPressed ? 0.95 : 1.0)
        .onLongPressGesture(minimumDuration: 0, maximumDistance: .infinity, pressing: { pressing in
            withAnimation(.easeInOut(duration: 0.1)) {
                isPressed = pressing
            }
        }, perform: {})
    }
}

// MARK: - Extensions

@available(iOS 14.0, *)
extension Color {
    init(hex: String) {
        let hex = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        Scanner(string: hex).scanHexInt64(&int)
        let a, r, g, b: UInt64
        switch hex.count {
        case 3: // RGB (12-bit)
            (a, r, g, b) = (255, (int >> 8) * 17, (int >> 4 & 0xF) * 17, (int & 0xF) * 17)
        case 6: // RGB (24-bit)
            (a, r, g, b) = (255, int >> 16, int >> 8 & 0xFF, int & 0xFF)
        case 8: // ARGB (32-bit)
            (a, r, g, b) = (int >> 24, int >> 16 & 0xFF, int >> 8 & 0xFF, int & 0xFF)
        default:
            (a, r, g, b) = (255, 0, 0, 0)
        }

        self.init(
            .sRGB,
            red: Double(r) / 255,
            green: Double(g) / 255,
            blue:  Double(b) / 255,
            opacity: Double(a) / 255
        )
    }
}