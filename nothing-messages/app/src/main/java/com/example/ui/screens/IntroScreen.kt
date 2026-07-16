package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.NothingDotMatrixText
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

import android.content.Context
import android.content.ContextWrapper
import android.app.Activity
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

private fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

enum class IntroPhase {
    START,
    IDLE,
    WARP,
    STRETCH_RING,
    BOUNCE_PLACE,
    REVEAL_LOGIN
}

@Composable
fun NothingDotsBackground(
    modifier: Modifier = Modifier,
    isWarping: Boolean = false,
    warpFactor: Float = 0f,
    dotAlpha: Float = 0.5f,
    glowAlpha: Float = 0.18f,
    particleCount: Int = 1200,
    pulseEnabled: Boolean = true,
    dotColor: Color = Color.White,
    glowColor: Color = Color.White
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }

    val particles = remember(particleCount) {
        List(particleCount) {
            Particle(
                x = (Random.nextFloat() - 0.5f) * screenWidthPx * 2.8f,
                y = (Random.nextFloat() - 0.5f) * screenHeightPx * 2.8f,
                size = 1.0f + Random.nextFloat() * 3.0f,
                targetY = 0f,
                speed = 0.2f + Random.nextFloat() * 1.0f
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "dots_bg")
    val glowPulse = infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = SineEaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val driftX = infiniteTransition.animateFloat(
        initialValue = -35f,
        targetValue = 35f,
        animationSpec = infiniteRepeatable(
            animation = tween(7000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift_x"
    )
    val driftY = infiniteTransition.animateFloat(
        initialValue = -25f,
        targetValue = 25f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift_y"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val centerX = size.width / 2
        val centerY = size.height / 2
        val time = System.currentTimeMillis() / 1000f

        // Ambient Glow
        val currentGlowAlpha = if (pulseEnabled) glowAlpha * (1.0f + glowPulse.value) else 0f
        if (currentGlowAlpha > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = currentGlowAlpha),
                        Color.Transparent
                    ),
                    center = Offset(centerX, centerY),
                    radius = 500f * (1f + warpFactor * 1.5f)
                ),
                radius = 500f * (1f + warpFactor * 1.5f),
                center = Offset(centerX, centerY)
            )
        }

        particles.forEachIndexed { index, p ->
            val driftOffsetX = driftX.value * sin(time * p.speed + index).toFloat()
            val driftOffsetY = driftY.value * cos(time * p.speed + index).toFloat()
            
            val basePosX = p.x + driftOffsetX
            val basePosY = p.y + driftOffsetY

            val currentWarpFactor = 1f + warpFactor * warpFactor * 90f
            val currentX = centerX + basePosX * currentWarpFactor
            val currentY = centerY + basePosY * currentWarpFactor

            if (warpFactor > 0.05f) {
                val stretch = warpFactor * 600f
                drawLine(
                    color = dotColor.copy(alpha = (dotAlpha * (1f - warpFactor * 1.2f)).coerceAtLeast(0f)),
                    start = Offset(currentX, currentY),
                    end = Offset(currentX + (basePosX / 250f) * stretch, currentY + (basePosY / 250f) * stretch),
                    strokeWidth = p.size * (1f + warpFactor * 4.5f),
                    cap = StrokeCap.Round
                )
            } else {
                drawCircle(
                    color = dotColor.copy(alpha = dotAlpha),
                    radius = p.size,
                    center = Offset(currentX, currentY)
                )
            }
        }
    }
}

@Composable
fun IntroAnimationScreen(
    viewModel: MainViewModel,
    onFinished: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activityContext = context.findActivity() ?: context
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var phase by remember { mutableStateOf(IntroPhase.START) }
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val warpAnim = animateFloatAsState(
        targetValue = if (phase == IntroPhase.WARP) 1f else 0f,
        animationSpec = tween(3500, easing = CubicBezierEasing(0.7f, 0f, 0.2f, 1f)),
        label = "warp"
    )

    val stretchAnim = animateFloatAsState(
        targetValue = if (phase == IntroPhase.STRETCH_RING) 1f else 0f,
        animationSpec = tween(1300, easing = FastOutSlowInEasing),
        label = "stretch"
    )

    val bounceAnim = animateFloatAsState(
        targetValue = if (phase == IntroPhase.BOUNCE_PLACE || phase == IntroPhase.REVEAL_LOGIN) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow),
        label = "bounce"
    )

    val loginAlpha = animateFloatAsState(
        targetValue = if (phase == IntroPhase.REVEAL_LOGIN) 1f else 0f,
        animationSpec = tween(1200, delayMillis = 400),
        label = "loginAlpha"
    )

    LaunchedEffect(Unit) {
        delay(400)
        phase = IntroPhase.IDLE
        delay(4000) 
        phase = IntroPhase.WARP
        delay(3300)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        phase = IntroPhase.STRETCH_RING
        delay(1200)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        phase = IntroPhase.BOUNCE_PLACE
        delay(1500)
        phase = IntroPhase.REVEAL_LOGIN
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (phase == IntroPhase.START || phase == IntroPhase.IDLE || phase == IntroPhase.WARP) {
            NothingDotsBackground(
                isWarping = phase == IntroPhase.WARP,
                warpFactor = warpAnim.value,
                particleCount = 800, // High density for intro
                pulseEnabled = viewModel.isPulsingEnabled
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2
            val centerY = size.height / 2

            // Ring Animation
            if (phase == IntroPhase.STRETCH_RING || phase == IntroPhase.BOUNCE_PLACE || phase == IntroPhase.REVEAL_LOGIN) {
                val baseRadius = 150f 
                val ringRadius = if (phase == IntroPhase.STRETCH_RING) {
                    baseRadius * stretchAnim.value * 1.6f
                } else {
                    baseRadius * (1.6f - (bounceAnim.value * 0.6f))
                }
                
                val iconYOffset = if (phase == IntroPhase.REVEAL_LOGIN) -220.dp.toPx() * loginAlpha.value else 0f

                drawCircle(
                    color = Color.White.copy(alpha = 0.6f),
                    radius = ringRadius,
                    center = Offset(centerX, centerY + iconYOffset),
                    style = Stroke(width = 2.5f)
                )
            }
        }

        // 4. App Icon - Ensuring perfect concentric alignment
        if (phase == IntroPhase.STRETCH_RING || phase == IntroPhase.BOUNCE_PLACE || phase == IntroPhase.REVEAL_LOGIN) {
            val iconAlphaVal = if (phase == IntroPhase.STRETCH_RING) stretchAnim.value else 1f
            // Icon should follow the same bounce scale as the ring
            val iconScale = if (phase == IntroPhase.BOUNCE_PLACE || phase == IntroPhase.REVEAL_LOGIN) 1.6f - (bounceAnim.value * 0.6f) else 1f
            val iconYOffset = if (phase == IntroPhase.REVEAL_LOGIN) -220.dp * loginAlpha.value else 0.dp

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset(y = iconYOffset)
                    .graphicsLayer {
                        alpha = iconAlphaVal
                        scaleX = iconScale
                        scaleY = iconScale
                        // Explicitly centering transform origin
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(108.dp) // Standard adaptive icon size
                        .clip(CircleShape)
                        .background(Color.Black)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_background),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // 5. Login UI reveal
        if (phase == IntroPhase.REVEAL_LOGIN) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp, vertical = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = loginAlpha.value
                            translationY = 10f * (1f - loginAlpha.value)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NothingDotMatrixText(
                        text = "NOTHING",
                        dotSize = 3.2.dp,
                        charSpacing = 4.2.dp,
                        activeColor = Color.White
                    )
                    Text(
                        text = "Messages",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.5.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(72.dp))

                Column(
                    modifier = Modifier.graphicsLayer {
                        alpha = loginAlpha.value
                        translationY = 20f * (1f - loginAlpha.value)
                    }
                ) {
                    Button(
                        onClick = {
                            Log.d("IntroScreen", "Button Clicked! Starting sign-in flow. Context: ${context.javaClass.name}, ActivityContext: ${activityContext.javaClass.name}")
                            scope.launch {
                                try {
                                    Log.d("IntroScreen", "Building GetGoogleIdOption")
                                    val googleIdOption = GetGoogleIdOption.Builder()
                                        .setFilterByAuthorizedAccounts(false)
                                        .setServerClientId("835177013409-790e21mf0bf2a28l3dnc8gu85nsda0oq.apps.googleusercontent.com") // Replace with actual web client ID
                                        .setAutoSelectEnabled(false)
                                        .build()

                                    Log.d("IntroScreen", "Building GetCredentialRequest")
                                    val request = GetCredentialRequest.Builder()
                                        .addCredentialOption(googleIdOption)
                                        .build()

                                    Log.d("IntroScreen", "Calling getCredential...")
                                    val result = credentialManager.getCredential(activityContext, request)
                                    val credential = result.credential
                                    Log.d("IntroScreen", "Credential retrieved: ${credential.javaClass.name}")
                                    
                                    if (credential is androidx.credentials.CustomCredential && credential.type == com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                                        Log.d("IntroScreen", "CustomCredential is Google ID Token Credential")
                                        val googleIdTokenCredential = com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.createFrom(credential.data)
                                        val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                                        Log.d("IntroScreen", "Signing in with Firebase...")
                                        FirebaseAuth.getInstance().signInWithCredential(firebaseCredential)
                                            .addOnCompleteListener { task ->
                                                if (task.isSuccessful) {
                                                    Log.d("IntroScreen", "Firebase sign in successful!")
                                                    FirebaseAuth.getInstance().currentUser?.let { user ->
                                                        viewModel.onUserLoggedIn(user)
                                                    }
                                                } else {
                                                    Log.e("IntroScreen", "Firebase sign in failed", task.exception)
                                                    viewModel.enterGuestMode(true)
                                                }
                                            }
                                    } else {
                                        Log.e("IntroScreen", "Invalid credential type: ${credential.javaClass.name}")
                                        viewModel.enterGuestMode(true)
                                    }
                                } catch (e: androidx.credentials.exceptions.GetCredentialException) {
                                    Log.e("IntroScreen", "GetCredentialException during credential request: ${e.errorMessage}", e)
                                    viewModel.enterGuestMode(true)
                                } catch (e: Throwable) {
                                    Log.e("IntroScreen", "Unexpected error during login", e)
                                    viewModel.enterGuestMode(true)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                    ) {
                        Text("Sign in with Google", fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedButton(
                        onClick = { viewModel.enterGuestMode(true) },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(28.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text("Continue as guest", fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }

                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

val SineEaseInOut = CubicBezierEasing(0.445f, 0.05f, 0.55f, 0.95f)

data class Particle(
    val x: Float,
    val y: Float,
    val size: Float,
    val targetY: Float,
    val speed: Float
)
