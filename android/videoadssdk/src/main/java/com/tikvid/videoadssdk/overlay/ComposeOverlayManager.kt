package com.tikvid.videoadssdk.overlay

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import com.tikvid.videoadssdk.*
import kotlinx.coroutines.delay

/**
 * Compose-based overlay manager for TikTok-style video ad overlays
 * Handles:
 * - Creator branding (PiP style)
 * - Dynamic CTA buttons with animations
 * - Gesture handling
 * - Smooth 60fps animations
 */
class ComposeOverlayManager(
    private val context: Context,
    private val composeView: ComposeView,
    private val ad: VideoAd,
    private val events: AdEvents,
    private val onCTAClick: (String) -> Unit
) {
    
    private var ctaVisible by mutableStateOf(false)
    private var ctaShown = false
    
    init {
        setupOverlays()
    }
    
    private fun setupOverlays() {
        composeView.setContent {
            VideoAdOverlayContent()
        }
    }
    
    @Composable
    fun VideoAdOverlayContent() {
        Box(modifier = Modifier.fillMaxSize()) {
            
            // Creator Branding Overlay (PiP style)
            CreatorBrandingOverlay(
                branding = ad.creatorBranding,
                modifier = Modifier.align(getAlignmentFromPosition(ad.creatorBranding.overlayPosition))
            )
            
            // Dynamic CTA Overlay
            AnimatedVisibility(
                visible = ctaVisible,
                enter = getEnterAnimation(ad.ctaData.animationType),
                exit = fadeOut(animationSpec = tween(300)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                CTAButton(
                    ctaData = ad.ctaData,
                    onClick = {
                        onCTAClick(ad.ctaData.actionUrl)
                        hideCTA()
                    }
                )
            }
            
            // Gesture overlay for player control
            GestureOverlay(
                modifier = Modifier.fillMaxSize(),
                onTap = { events.onViewabilityChanged?.invoke(100) },
                onDoubleTap = { /* Handle like/favorite */ }
            )
        }
    }
    
    @Composable
    private fun CreatorBrandingOverlay(
        branding: CreatorBranding,
        modifier: Modifier = Modifier
    ) {
        Card(
            modifier = modifier
                .padding(12.dp)
                .clip(RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(
                containerColor = Color.Black.copy(alpha = 0.6f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Creator avatar
                AsyncImage(
                    model = branding.avatarUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
                
                // Creator info
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "@${branding.username}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        
                        // Verification badge
                        if (branding.verificationBadge) {
                            Icon(
                                painter = rememberAsyncImagePainter("✓"), // Use actual verification icon
                                contentDescription = "Verified",
                                tint = Color.Blue,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                    
                    Text(
                        text = "Creator",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
    
    @Composable
    private fun CTAButton(
        ctaData: CTAData,
        onClick: () -> Unit
    ) {
        var isPressed by remember { mutableStateOf(false) }
        
        Button(
            onClick = onClick,
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .height(48.dp)
                .fillMaxWidth(0.8f)
                .animateContentSize()
                .then(
                    if (isPressed) Modifier.scale(0.95f)
                    else Modifier.scale(1f)
                ),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(android.graphics.Color.parseColor(ctaData.backgroundColor)),
                contentColor = Color(android.graphics.Color.parseColor(ctaData.textColor))
            ),
            shape = RoundedCornerShape(24.dp),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 6.dp,
                pressedElevation = 2.dp
            )
        ) {
            Text(
                text = ctaData.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
        
        // Auto-hide CTA after display duration
        LaunchedEffect(ctaVisible) {
            if (ctaVisible) {
                delay(ctaData.displayDuration)
                hideCTA()
            }
        }
    }
    
    @Composable
    private fun GestureOverlay(
        modifier: Modifier = Modifier,
        onTap: () -> Unit,
        onDoubleTap: () -> Unit
    ) {
        Box(
            modifier = modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    onTap()
                }
        )
        // Note: For double-tap, you'd need to implement custom gesture detection
        // This is a simplified version
    }
    
    private fun getEnterAnimation(animationType: CTAAnimation): EnterTransition {
        return when (animationType) {
            CTAAnimation.SLIDE_UP -> slideInVertically(
                initialOffsetY = { fullHeight -> fullHeight },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ) + fadeIn()
            
            CTAAnimation.SLIDE_DOWN -> slideInVertically(
                initialOffsetY = { fullHeight -> -fullHeight },
                animationSpec = tween(500, easing = FastOutSlowInEasing)
            ) + fadeIn()
            
            CTAAnimation.FADE_IN -> fadeIn(
                animationSpec = tween(400, easing = LinearOutSlowInEasing)
            )
            
            CTAAnimation.SCALE_IN -> scaleIn(
                initialScale = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) + fadeIn()
            
            CTAAnimation.BOUNCE_IN -> scaleIn(
                initialScale = 0f,
                animationSpec = keyframes {
                    durationMillis = 600
                    0f at 0 with LinearOutSlowInEasing
                    1.2f at 400 with OvershootInterpolator().toEasing()
                    1f at 600 with LinearOutSlowInEasing
                }
            ) + fadeIn()
        }
    }
    
    private fun getAlignmentFromPosition(position: OverlayPosition): Alignment {
        return when (position) {
            OverlayPosition.TOP_LEFT -> Alignment.TopStart
            OverlayPosition.TOP_RIGHT -> Alignment.TopEnd
            OverlayPosition.BOTTOM_LEFT -> Alignment.BottomStart
            OverlayPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
            OverlayPosition.CENTER -> Alignment.Center
        }
    }
    
    // Public methods for player control
    fun showCTA() {
        if (!ctaShown) {
            ctaVisible = true
            ctaShown = true
        }
    }
    
    fun hideCTA() {
        ctaVisible = false
    }
    
    fun shouldShowCTA(): Boolean {
        return !ctaShown
    }
    
    fun cleanup() {
        // Clean up any resources if needed
        ctaVisible = false
        ctaShown = false
    }
}

// Extension function to convert Android Interpolator to Compose Easing
private fun android.view.animation.Interpolator.toEasing(): Easing {
    return Easing { fraction ->
        this.getInterpolation(fraction)
    }
}

/**
 * Standalone Composable for creator branding - can be reused
 */
@Composable
fun CreatorBrandingOverlay(
    branding: CreatorBranding,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .padding(12.dp)
            .clip(RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(
            containerColor = Color.Black.copy(alpha = 0.6f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Creator avatar with loading state
            AsyncImage(
                model = branding.avatarUrl,
                contentDescription = "Creator avatar",
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.Gray.copy(alpha = 0.3f)),
                contentScale = ContentScale.Crop,
                placeholder = rememberAsyncImagePainter(
                    android.R.drawable.ic_menu_gallery
                )
            )
            
            // Creator info
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "@${branding.username}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    
                    // Verification badge
                    if (branding.verificationBadge) {
                        Surface(
                            modifier = Modifier.size(12.dp),
                            shape = CircleShape,
                            color = Color.Blue
                        ) {
                            Box(
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "✓",
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                
                Text(
                    text = "Creator",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 10.sp
                )
            }
        }
    }
}