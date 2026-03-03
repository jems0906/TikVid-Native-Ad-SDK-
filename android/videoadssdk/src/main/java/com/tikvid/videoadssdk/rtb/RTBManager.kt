package com.tikvid.videoadssdk.rtb

import com.tikvid.videoadssdk.*
import com.tikvid.videoadssdk.core.ConfigurationManager
import kotlinx.coroutines.*
import java.util.*
import kotlin.random.Random

/**
 * Real-Time Bidding (RTB) Manager - Mock RTB simulation
 * 
 * Features:
 * - User segmentation-based bidding
 * - Highest CPM creative selection
 * - Advertiser competition simulation
 * - Dynamic pricing based on inventory levels
 * - Performance-based bid adjustments
 */
class RTBManager(
    private val configurationManager: ConfigurationManager
) {
    
    private var currentUserProfile: TargetingData? = null
    private val advertiserPool = createAdvertiserPool()
    private val bidHistory = mutableMapOf<String, List<BidResult>>()
    
    // Market dynamics
    private var inventoryLevel = 0.7f // 70% inventory available
    private var demandMultiplier = 1.0f
    
    companion object {
        const val BASE_CPM = 2.50
        const val MAX_CPM = 15.00
        const val MIN_CPM = 0.50
        const val BID_TIMEOUT_MS = 100L // Fast RTB response
    }
    
    /**
     * Execute RTB auction for ad unit
     */
    suspend fun conductAuction(
        adUnitId: String,
        config: AdPlaybackConfig
    ): RTBAuctionResult = withContext(Dispatchers.IO) {
        
        val auctionStart = System.currentTimeMillis()
        
        try {
            // Generate bids from multiple advertisers
            val bids = generateAdvertiserBids(adUnitId)
            
            if (bids.isEmpty()) {
                return@withContext RTBAuctionResult.NoFill(
                    reason = "No eligible advertisers",
                    auctionTimeMs = System.currentTimeMillis() - auctionStart
                )
            }
            
            // Select winning bid (highest CPM with quality considerations)
            val winningBid = selectWinningBid(bids)
            
            // Create ad creative from winning bid
            val adCreative = createAdFromBid(winningBid, adUnitId)
            
            // Record auction result
            recordAuctionResult(adUnitId, bids, winningBid)
            
            RTBAuctionResult.Success(
                ad = adCreative,
                winningBid = winningBid,
                auctionTimeMs = System.currentTimeMillis() - auctionStart,
                totalBids = bids.size
            )
            
        } catch (e: Exception) {
            RTBAuctionResult.Error(
                error = e.message ?: "RTB auction failed",
                auctionTimeMs = System.currentTimeMillis() - auctionStart
            )
        }
    }
    
    /**
     * Update user targeting profile for better ad matching
     */
    fun updateUserProfile(targetingData: TargetingData) {
        currentUserProfile = targetingData
        
        // Adjust demand multiplier based on user profile
        demandMultiplier = calculateDemandMultiplier(targetingData)
    }
    
    private suspend fun generateAdvertiserBids(adUnitId: String): List<AdvertiserBid> {
        val bids = mutableListOf<AdvertiserBid>()
        
        // Simulate parallel bidding from multiple advertisers
        val bidJobs = advertiserPool.map { advertiser ->
            async {
                if (shouldAdvertiserBid(advertiser, adUnitId)) {
                    generateBidFromAdvertiser(advertiser, adUnitId)
                } else null
            }
        }
        
        // Collect all bids with timeout
        withTimeoutOrNull(BID_TIMEOUT_MS) {
            bidJobs.awaitAll().filterNotNull().forEach { bid ->
                bids.add(bid)
            }
        }
        
        return bids
    }
    
    private fun generateBidFromAdvertiser(advertiser: Advertiser, adUnitId: String): AdvertiserBid {
        val baseCpm = calculateBaseCpm(advertiser, adUnitId)
        val adjustedCpm = applyMarketAdjustments(baseCpm, advertiser)
        
        return AdvertiserBid(
            advertiserId = advertiser.id,
            campaignId = generateCampaignId(advertiser),
            creativeId = selectCreativeForUser(advertiser),
            cpm = adjustedCpm,
            bidTimestamp = System.currentTimeMillis(),
            userSegment = determineUserSegment(),
            qualityScore = calculateQualityScore(advertiser),
            creativeMetadata = generateCreativeMetadata(advertiser)
        )
    }
    
    private fun calculateBaseCpm(advertiser: Advertiser, adUnitId: String): Double {
        var cpm = BASE_CPM
        
        // Adjust based on advertiser category
        cpm *= when (advertiser.category) {
            AdvertiserCategory.GAMING -> 1.8
            AdvertiserCategory.ECOMMERCE -> 1.5
            AdvertiserCategory.FINTECH -> 2.2
            AdvertiserCategory.ENTERTAINMENT -> 1.3
            AdvertiserCategory.FOOD_DELIVERY -> 1.6
            AdvertiserCategory.FASHION -> 1.4
            AdvertiserCategory.TRAVEL -> 1.7
        }
        
        // Adjust based on user profile
        currentUserProfile?.let { profile ->
            // Higher CPM for targeted users
            if (advertiser.targetAudience.intersect(profile.interests.toSet()).isNotEmpty()) {
                cpm *= 1.4
            }
            
            // Peak hours adjustment
            if (isPeakTime()) {
                cpm *= 1.2
            }
        }
        
        // Historical performance adjustment
        val performanceMultiplier = getPerformanceMultiplier(advertiser.id, adUnitId)
        cpm *= performanceMultiplier
        
        return cpm.coerceIn(MIN_CPM, MAX_CPM)
    }
    
    private fun applyMarketAdjustments(baseCpm: Double, advertiser: Advertiser): Double {
        var adjustedCpm = baseCpm
        
        // Supply and demand adjustment
        val inventoryMultiplier = when {
            inventoryLevel < 0.3 -> 1.5 // Low inventory = higher prices
            inventoryLevel > 0.8 -> 0.8 // High inventory = lower prices
            else -> 1.0
        }
        
        adjustedCpm *= inventoryMultiplier * demandMultiplier
        
        // Advertiser budget/bid strategy
        adjustedCpm *= advertiser.bidStrategy.multiplier
        
        // Add some randomness for realistic auction dynamics
        val randomFactor = Random.nextDouble(0.9, 1.1)
        adjustedCpm *= randomFactor
        
        return adjustedCpm.coerceIn(MIN_CPM, MAX_CPM)
    }
    
    private fun selectWinningBid(bids: List<AdvertiserBid>): AdvertiserBid {
        // Sort by effective CPM (CPM * quality score)
        return bids.maxByOrNull { bid ->
            bid.cpm * bid.qualityScore
        } ?: bids.first()
    }
    
    private fun createAdFromBid(bid: AdvertiserBid, adUnitId: String): VideoAd {
        val creative = bid.creativeMetadata
        
        return VideoAd(
            id = "${creative.creativeId}_${System.currentTimeMillis()}",
            videoUrl = creative.videoUrl,
            thumbnailUrl = creative.thumbnailUrl,
            duration = creative.duration,
            creatorBranding = CreatorBranding(
                avatarUrl = creative.creatorAvatarUrl,
                username = creative.creatorUsername,
                verificationBadge = creative.isVerifiedCreator,
                overlayPosition = OverlayPosition.TOP_RIGHT
            ),
            ctaData = CTAData(
                text = creative.ctaText,
                backgroundColor = creative.ctaBackgroundColor,
                textColor = creative.ctaTextColor,
                actionUrl = creative.landingUrl,
                showAtTimestamp = (creative.duration * 0.7).toLong(), // Show at 70%
                animationType = CTAAnimation.SLIDE_UP,
                displayDuration = 5000L
            ),
            targetingData = currentUserProfile ?: generateDefaultTargeting(),
            bidData = BidData(
                cpm = bid.cpm,
                advertiserId = bid.advertiserId,
                campaignId = bid.campaignId,
                creativeId = bid.creativeId,
                userSegment = bid.userSegment,
                bidTimestamp = bid.bidTimestamp
            ),
            trackingUrls = generateTrackingUrls(bid, adUnitId)
        )
    }
    
    private fun shouldAdvertiserBid(advertiser: Advertiser, adUnitId: String): Boolean {
        // Budget check
        if (advertiser.dailyBudgetSpent >= advertiser.dailyBudgetLimit) return false
        
        // Targeting match
        currentUserProfile?.let { profile ->
            if (!isTargetingMatch(advertiser, profile)) return false
        }
        
        // Frequency capping
        if (isFrequencyCapped(advertiser.id, adUnitId)) return false
        
        // Random participation (simulate real-world RTB)
        return Random.nextFloat() < advertiser.bidProbability
    }
    
    private fun calculateQualityScore(advertiser: Advertiser): Double {
        var score = 1.0
        
        // Historical CTR impact
        score *= (0.5 + advertiser.historicalCTR * 10) // CTR boost
        
        // Creative quality
        score *= advertiser.creativeQualityScore
        
        // Brand safety
        if (advertiser.brandSafetyScore > 0.8) score *= 1.1
        
        return score.coerceIn(0.1, 2.0)
    }
    
    private fun determineUserSegment(): String {
        return currentUserProfile?.let { profile ->
            when {
                profile.interests.contains("gaming") -> "gamers"
                profile.interests.contains("shopping") -> "shoppers"
                profile.interests.contains("food") -> "foodies"
                profile.ageRange == "18-24" -> "gen_z"
                profile.ageRange == "25-34" -> "millennials"
                else -> "general"
            }
        } ?: "unknown"
    }
    
    private fun calculateDemandMultiplier(targetingData: TargetingData): Float {
        var multiplier = 1.0f
        
        // High-value demographics increase demand
        when (targetingData.ageRange) {
            "25-34", "35-44" -> multiplier += 0.2f
            "18-24" -> multiplier += 0.1f
        }
        
        // Valuable interests
        val valuableInterests = listOf("shopping", "fintech", "gaming", "travel")
        val matchCount = targetingData.interests.count { it in valuableInterests }
        multiplier += matchCount * 0.1f
        
        return multiplier.coerceIn(0.8f, 2.0f)
    }
    
    private fun getPerformanceMultiplier(advertiserId: String, adUnitId: String): Double {
        // Simulate performance-based bid adjustments
        val key = "${advertiserId}_${adUnitId}"
        return when (Random.nextInt(3)) {
            0 -> 1.2 // High performer
            1 -> 1.0 // Average performer
            else -> 0.8 // Low performer
        }
    }
    
    private fun isPeakTime(): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour in 18..22 || hour in 12..14 // Evening or lunch peak
    }
    
    private fun isTargetingMatch(advertiser: Advertiser, profile: TargetingData): Boolean {
        // Device type match
        if (!advertiser.targetDeviceTypes.contains(profile.deviceType)) return false
        
        // Interest match
        val interestMatch = advertiser.targetAudience.intersect(profile.interests.toSet()).isNotEmpty()
        if (!interestMatch && advertiser.targetAudience.isNotEmpty()) return false
        
        // Age range match (simplified)
        if (advertiser.targetAgeRanges.isNotEmpty() && 
            !advertiser.targetAgeRanges.contains(profile.ageRange)) return false
        
        return true
    }
    
    private fun isFrequencyCapped(advertiserId: String, adUnitId: String): Boolean {
        // Simulate frequency capping - max 3 ads per hour per advertiser
        return Random.nextFloat() < 0.1f // 10% chance of being frequency capped
    }
    
    private fun generateCampaignId(advertiser: Advertiser): String {
        return "${advertiser.id}_campaign_${Random.nextInt(1000, 9999)}"
    }
    
    private fun selectCreativeForUser(advertiser: Advertiser): String {
        return "${advertiser.id}_creative_${Random.nextInt(100, 999)}"
    }
    
    private fun generateCreativeMetadata(advertiser: Advertiser): CreativeMetadata {
        val creatives = mockCreativeDatabase[advertiser.category] ?: emptyList()
        val creative = creatives.randomOrNull() ?: CreativeMetadata.default()
        
        return creative.copy(
            creativeId = "${advertiser.id}_${creative.creativeId}",
            landingUrl = "https://${advertiser.domain}/landing?campaign=${generateCampaignId(advertiser)}"
        )
    }
    
    private fun generateTrackingUrls(bid: AdvertiserBid, adUnitId: String): TrackingUrls {
        val baseUrl = "https://tracking.tikvid.com"
        val params = "?advertiser=${bid.advertiserId}&campaign=${bid.campaignId}&creative=${bid.creativeId}&adunit=${adUnitId}"
        
        return TrackingUrls(
            impressionUrl = "$baseUrl/impression$params",
            viewStartUrl = "$baseUrl/view_start$params",
            quarterPlayUrl = "$baseUrl/quartile_1$params",
            halfPlayUrl = "$baseUrl/quartile_2$params",
            threeQuarterPlayUrl = "$baseUrl/quartile_3$params",
            completePlayUrl = "$baseUrl/complete$params",
            ctaClickUrl = "$baseUrl/cta_click$params",
            conversionUrl = "$baseUrl/conversion$params"
        )
    }
    
    private fun generateDefaultTargeting(): TargetingData {
        return TargetingData(
            ageRange = "25-34",
            interests = listOf("general"),
            location = "US",
            deviceType = DeviceType.PHONE,
            timeOfDay = "evening"
        )
    }
    
    private fun recordAuctionResult(
        adUnitId: String,
        allBids: List<AdvertiserBid>,
        winningBid: AdvertiserBid
    ) {
        // Record for analytics and optimization
        val result = BidResult(
            adUnitId = adUnitId,
            timestamp = System.currentTimeMillis(),
            totalBids = allBids.size,
            winningCpm = winningBid.cpm,
            averageCpm = allBids.map { it.cpm }.average(),
            winningAdvertiser = winningBid.advertiserId
        )
        
        val history = bidHistory.getOrDefault(adUnitId, emptyList()).toMutableList()
        history.add(result)
        bidHistory[adUnitId] = history.takeLast(100) // Keep last 100 results
    }
    
    /**
     * Get auction performance metrics
     */
    fun getAuctionMetrics(adUnitId: String): AuctionMetrics? {
        val history = bidHistory[adUnitId] ?: return null
        
        return AuctionMetrics(
            averageCpm = history.map { it.winningCpm }.average(),
            averageBidCount = history.map { it.totalBids }.average(),
            fillRate = history.size.toFloat() / history.size, // Simplified
            topAdvertisers = history.groupBy { it.winningAdvertiser }
                .mapValues { it.value.size }
                .entries.sortedByDescending { it.value }
                .take(3)
                .map { it.key }
        )
    }
    
    private fun createAdvertiserPool(): List<Advertiser> {
        return listOf(
            Advertiser(
                id = "adv_001",
                name = "GameStorm Studios",
                category = AdvertiserCategory.GAMING,
                domain = "gamestorm.com",
                dailyBudgetLimit = 10000.0,
                dailyBudgetSpent = 3500.0,
                bidStrategy = BidStrategy.AGGRESSIVE,
                targetAudience = listOf("gaming", "mobile_games", "action"),
                targetAgeRanges = listOf("18-24", "25-34"),
                targetDeviceTypes = listOf(DeviceType.PHONE),
                historicalCTR = 0.045,
                creativeQualityScore = 0.9,
                brandSafetyScore = 0.85,
                bidProbability = 0.8f
            ),
            Advertiser(
                id = "adv_002", 
                name = "FashionForward",
                category = AdvertiserCategory.FASHION,
                domain = "fashionforward.com",
                dailyBudgetLimit = 15000.0,
                dailyBudgetSpent = 7200.0,
                bidStrategy = BidStrategy.MODERATE,
                targetAudience = listOf("fashion", "shopping", "beauty"),
                targetAgeRanges = listOf("18-24", "25-34", "35-44"),
                targetDeviceTypes = listOf(DeviceType.PHONE),
                historicalCTR = 0.032,
                creativeQualityScore = 0.95,
                brandSafetyScore = 0.95,
                bidProbability = 0.9f
            ),
            Advertiser(
                id = "adv_003",
                name = "TechBank",
                category = AdvertiserCategory.FINTECH,
                domain = "techbank.com",
                dailyBudgetLimit = 25000.0,
                dailyBudgetSpent = 12000.0,
                bidStrategy = BidStrategy.CONSERVATIVE,
                targetAudience = listOf("finance", "investing", "banking"),
                targetAgeRanges = listOf("25-34", "35-44", "45-54"),
                targetDeviceTypes = listOf(DeviceType.PHONE),
                historicalCTR = 0.028,
                creativeQualityScore = 0.88,
                brandSafetyScore = 0.98,
                bidProbability = 0.7f
            )
            // Add more advertisers as needed
        )
    }
}

// Data classes and enums

sealed class RTBAuctionResult {
    data class Success(
        val ad: VideoAd,
        val winningBid: AdvertiserBid,
        val auctionTimeMs: Long,
        val totalBids: Int
    ) : RTBAuctionResult()
    
    data class NoFill(
        val reason: String,
        val auctionTimeMs: Long
    ) : RTBAuctionResult()
    
    data class Error(
        val error: String,
        val auctionTimeMs: Long
    ) : RTBAuctionResult()
}

data class AdvertiserBid(
    val advertiserId: String,
    val campaignId: String,
    val creativeId: String,
    val cpm: Double,
    val bidTimestamp: Long,
    val userSegment: String,
    val qualityScore: Double,
    val creativeMetadata: CreativeMetadata
)

data class Advertiser(
    val id: String,
    val name: String,
    val category: AdvertiserCategory,
    val domain: String,
    val dailyBudgetLimit: Double,
    var dailyBudgetSpent: Double,
    val bidStrategy: BidStrategy,
    val targetAudience: List<String>,
    val targetAgeRanges: List<String>,
    val targetDeviceTypes: List<DeviceType>,
    val historicalCTR: Double,
    val creativeQualityScore: Double,
    val brandSafetyScore: Double,
    val bidProbability: Float
)

enum class AdvertiserCategory {
    GAMING, ECOMMERCE, FINTECH, ENTERTAINMENT, FOOD_DELIVERY, FASHION, TRAVEL
}

enum class BidStrategy(val multiplier: Double) {
    AGGRESSIVE(1.3), MODERATE(1.0), CONSERVATIVE(0.8)
}

data class CreativeMetadata(
    val creativeId: String,
    val videoUrl: String,
    val thumbnailUrl: String,
    val duration: Long,
    val creatorAvatarUrl: String,
    val creatorUsername: String,
    val isVerifiedCreator: Boolean,
    val ctaText: String,
    val ctaBackgroundColor: String,
    val ctaTextColor: String,
    val landingUrl: String
) {
    companion object {
        fun default() = CreativeMetadata(
            creativeId = "default_creative",
            videoUrl = "https://example.com/default_video.mp4",
            thumbnailUrl = "https://example.com/default_thumb.jpg",
            duration = 15000L, // 15 seconds
            creatorAvatarUrl = "https://example.com/default_avatar.jpg",
            creatorUsername = "creator",
            isVerifiedCreator = false,
            ctaText = "Shop Now",
            ctaBackgroundColor = "#FF4081",
            ctaTextColor = "#FFFFFF",
            landingUrl = "https://example.com/landing"
        )
    }
}

data class BidResult(
    val adUnitId: String,
    val timestamp: Long,
    val totalBids: Int,
    val winningCpm: Double,
    val averageCpm: Double,
    val winningAdvertiser: String
)

data class AuctionMetrics(
    val averageCpm: Double,
    val averageBidCount: Double,
    val fillRate: Float,
    val topAdvertisers: List<String>
)

// Mock creative database
private val mockCreativeDatabase = mapOf(
    AdvertiserCategory.GAMING to listOf(
        CreativeMetadata(
            creativeId = "gaming_001",
            videoUrl = "https://cdn.example.com/gaming_ad_001.mp4",
            thumbnailUrl = "https://cdn.example.com/gaming_thumb_001.jpg",
            duration = 15000L,
            creatorAvatarUrl = "https://cdn.example.com/gamer_avatar_001.jpg",
            creatorUsername = "ProGamer123",
            isVerifiedCreator = true,
            ctaText = "Play Now",
            ctaBackgroundColor = "#00E676",
            ctaTextColor = "#000000",
            landingUrl = "https://game.example.com/download"
        )
    ),
    AdvertiserCategory.FASHION to listOf(
        CreativeMetadata(
            creativeId = "fashion_001",
            videoUrl = "https://cdn.example.com/fashion_ad_001.mp4",
            thumbnailUrl = "https://cdn.example.com/fashion_thumb_001.jpg",
            duration = 20000L,
            creatorAvatarUrl = "https://cdn.example.com/fashion_avatar_001.jpg",
            creatorUsername = "StyleInfluencer",
            isVerifiedCreator = true,
            ctaText = "Shop Style",
            ctaBackgroundColor = "#FF4081",
            ctaTextColor = "#FFFFFF",
            landingUrl = "https://fashion.example.com/collection"
        )
    )
)