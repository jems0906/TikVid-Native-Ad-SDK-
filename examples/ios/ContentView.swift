import SwiftUI
import VideoAdSDK

/**
 * TikVid Native Video Ad SDK - iOS Example
 * 
 * Demonstrates integration of the TikVid Video Ad SDK in an iOS app
 * with TikTok-style vertical video feed implementation using SwiftUI.
 * 
 * Features showcased:
 * - SDK initialization with async/await patterns
 * - Vertical video feed with native SwiftUI components
 * - Event handling for viewability and CTA interactions
 * - Background App Refresh integration for preloading
 * - Performance monitoring and analytics
 * 
 * @version 1.0.0
 * @since March 2026
 */
@available(iOS 14.0, *)
@main
struct VideoAdSDKDemoApp: App {
    
    init() {
        // Initialize VideoAdSDK on app launch
        VideoAdSDK.shared.initialize(
            sdkKey: "demo_sdk_key_12345",
            configuration: SDKConfiguration(
                enablePreloading: true,
                preloadLimit: 3,
                enableAnalytics: true,
                enableDebugLogging: true,
                targetFps: 60
            )
        )
    }
    
    var body: some Scene {
        WindowGroup {
            ContentView()
                .onAppear {
                    // Preload ads for better performance
                    VideoAdSDK.shared.preloadAds(
                        adUnitIds: [
                            "native_feed_1",
                            "native_feed_2", 
                            "native_feed_3"
                        ],
                        count: 3
                    )
                }
                .onReceive(NotificationCenter.default.publisher(for: UIApplication.didEnterBackgroundNotification)) { _ in
                    VideoAdSDK.shared.pauseAllAds()
                }
                .onReceive(NotificationCenter.default.publisher(for: UIApplication.willEnterForegroundNotification)) { _ in
                    VideoAdSDK.shared.resumeAllAds()
                }
        }
    }
}

@available(iOS 14.0, *)
struct ContentView: View {
    
    @StateObject private var feedViewModel = FeedViewModel()
    
    var body: some View {
        NavigationView {
            ScrollView {
                LazyVStack(spacing: 0) {
                    ForEach(feedViewModel.feedItems) { item in
                        switch item {
                        case .videoAd(let adUnitId):
                            VideoAdItemView(adUnitId: adUnitId)
                                .frame(height: UIScreen.main.bounds.height)
                                .clipped()
                                
                        case .content(let content):
                            ContentItemView(content: content)
                                .frame(height: UIScreen.main.bounds.height)
                                .clipped()
                        }
                    }
                }
            }
            .ignoresSafeArea()
            .navigationTitle("TikVid SDK Demo")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

@available(iOS 14.0, *)
struct VideoAdItemView: View {
    let adUnitId: String
    
    @State private var adSessionId: String?
    @State private var loadTimeMs: TimeInterval = 0
    @State private var viewabilityPercentage: Int = 0
    @State private var errorMessage: String?
    @State private var debugInfo = ""
    
    var body: some View {
        ZStack {
            // Video ad container
            VideoAdContainerView(
                adUnitId: adUnitId,
                onAdResult: handleAdResult,
                onViewabilityChanged: { percentage in
                    viewabilityPercentage = percentage
                    updateDebugInfo()
                },
                onCTAClicked: { url in
                    print("🖱️ CTA clicked: \(url)")
                    // Open URL or handle custom action
                    if let url = URL(string: url) {
                        UIApplication.shared.open(url)
                    }
                }
            )
            
            // Debug overlay (top-left)
            VStack {
                HStack {
                    if !debugInfo.isEmpty {
                        DebugOverlayView(
                            adUnitId: adUnitId,
                            debugInfo: debugInfo,
                            error: errorMessage
                        )
                    }
                    Spacer()
                }
                Spacer()
            }
            .padding(8)
        }
        .onAppear {
            updateDebugInfo()
        }
    }
    
    private func handleAdResult(_ result: AdResult) {
        switch result {
        case .success(let sessionId, let ad, let loadTime):
            adSessionId = sessionId
            loadTimeMs = loadTime
            errorMessage = nil
            print("🚀 Ad success: \(sessionId), Load time: \(loadTime)ms")
            
        case .failure(let error, let message):
            errorMessage = message ?? error.localizedDescription
            print("💥 Ad failed: \(error) - \(message ?? "Unknown error")")
        }
        updateDebugInfo()
    }
    
    private func updateDebugInfo() {
        var info = "Unit: \(adUnitId)\n"
        
        if loadTimeMs > 0 {
            info += "Load: \(Int(loadTimeMs * 1000))ms\n"
        }
        
        if viewabilityPercentage > 0 {
            info += "View: \(viewabilityPercentage)%\n"
        }
        
        if let sessionId = adSessionId {
            info += "Session: \(String(sessionId.prefix(8)))...\n"
        }
        
        debugInfo = info
    }
}

@available(iOS 14.0, *)
struct VideoAdContainerView: UIViewRepresentable {
    let adUnitId: String
    let onAdResult: (AdResult) -> Void
    let onViewabilityChanged: (Int) -> Void
    let onCTAClicked: (String) -> Void
    
    func makeUIView(context: Context) -> UIView {
        let containerView = UIView()
        containerView.backgroundColor = .black
        
        // Start ad loading
        Task {
            let result = await VideoAdSDK.shared.playAd(
                adUnitId: adUnitId,
                container: containerView,
                events: VideoAdEvents(
                    onAdLoaded: {
                        print("✅ Ad loaded for unit: \(adUnitId)")
                    },
                    onAdStarted: {
                        print("▶️ Ad started for unit: \(adUnitId)")
                    },
                    onAdError: { error in
                        print("❌ Ad error for unit \(adUnitId): \(error)")
                    },
                    onViewabilityChanged: { percentage in
                        onViewabilityChanged(percentage)
                        if percentage == 100 {
                            print("👁️ Ad 100% viewed: \(adUnitId)")
                        }
                    },
                    onCTAClicked: { url in
                        onCTAClicked(url)
                    },
                    onQuartileReached: { quartile in
                        print("📊 Quartile reached: \(quartile) for ad \(adUnitId)")
                    }
                )
            )
            
            DispatchQueue.main.async {
                onAdResult(result)
            }
        }
        
        return containerView
    }
    
    func updateUIView(_ uiView: UIView, context: Context) {
        // Update view if needed
    }
}

@available(iOS 14.0, *)
struct ContentItemView: View {
    let content: ContentItem
    
    var body: some View {
        ZStack {
            // Gradient background
            LinearGradient(
                gradient: Gradient(colors: [
                    Color.blue.opacity(0.6),
                    Color.purple.opacity(0.8)
                ]),
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            
            VStack(spacing: 24) {
                Spacer()
                
                VStack(spacing: 16) {
                    Text(content.title)
                        .font(.system(size: 28, weight: .bold))
                        .foregroundColor(.white)
                        .multilineTextAlignment(.center)
                    
                    Text(content.description)
                        .font(.system(size: 16, weight: .regular))
                        .foregroundColor(.white.opacity(0.9))
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 32)
                }
                
                Spacer()
                
                Button(action: {
                    print("Content clicked: \(content.title)")
                    // Handle content interaction
                }) {
                    Text("Learn More")
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 50)
                        .background(
                            RoundedRectangle(cornerRadius: 25)
                                .fill(Color.black.opacity(0.3))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 25)
                                        .stroke(Color.white.opacity(0.5), lineWidth: 1)
                                )
                        )
                }
                .padding(.horizontal, 40)
                .padding(.bottom, 60)
            }
        }
    }
}

@available(iOS 14.0, *)
struct DebugOverlayView: View {
    let adUnitId: String
    let debugInfo: String
    let error: String?
    
    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("Debug Info")
                .font(.system(size: 10, weight: .bold))
                .foregroundColor(.white)
            
            Text(debugInfo)
                .font(.system(size: 9, family: .monospaced))
                .foregroundColor(.white)
            
            if let error = error {
                Text("Error: \(error)")
                    .font(.system(size: 9, family: .monospaced))
                    .foregroundColor(.red)
            }
        }
        .padding(8)
        .background(
            RoundedRectangle(cornerRadius: 8)
                .fill(Color.black.opacity(0.7))
        )
    }
}

// MARK: - View Models and Data

@available(iOS 14.0, *)
class FeedViewModel: ObservableObject {
    @Published var feedItems: [FeedItem] = []
    
    init() {
        generateFeedItems()
    }
    
    private func generateFeedItems() {
        feedItems = [
            .content(ContentItem(
                title: "Welcome to TikVid SDK Demo",
                description: "This demonstrates TikTok-style video ads with native content integration."
            )),
            .videoAd("native_feed_1"),
            .content(ContentItem(
                title: "Performance Optimized",
                description: "Ads load in under 95ms with intelligent preloading and caching."
            )),
            .videoAd("native_feed_2"),
            .content(ContentItem(
                title: "Real-Time Bidding",
                description: "Mock RTB selects highest CPM ads based on user segments."
            )),
            .videoAd("native_feed_3"),
            .content(ContentItem(
                title: "Advanced Analytics", 
                description: "Track all ad events with precise timestamps and attribution."
            )),
            .videoAd("native_feed_4"),
            .content(ContentItem(
                title: "Native Experience",
                description: "Video ads blend seamlessly with SwiftUI content flow."
            )),
            .videoAd("native_feed_5")
        ]
    }
}

// Data models
enum FeedItem: Identifiable {
    case videoAd(String)
    case content(ContentItem)
    
    var id: String {
        switch self {
        case .videoAd(let adUnitId):
            return "ad_\(adUnitId)"
        case .content(let content):
            return "content_\(content.id)"
        }
    }
}

struct ContentItem: Identifiable {
    let id = UUID()
    let title: String
    let description: String
}

// MARK: - Preview

@available(iOS 14.0, *)
struct ContentView_Previews: PreviewProvider {
    static var previews: some View {
        ContentView()
    }
}