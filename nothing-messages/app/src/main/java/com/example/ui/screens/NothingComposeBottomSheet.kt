package com.example.ui.screens

import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.scale
import androidx.compose.material.icons.filled.Check
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.NothingDotMatrixText
import com.example.ui.theme.NothingRed

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NothingComposeBottomSheet(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    // Intro Entrance Animation
    var introScale by remember { androidx.compose.runtime.mutableStateOf(0f) }
    val animatedIntroScale by animateFloatAsState(
        targetValue = introScale,
        animationSpec = spring(
            dampingRatio = 0.55f, // Perfect bouncy feel
            stiffness = Spring.StiffnessLow
        ),
        label = "introScale"
    )

    androidx.compose.runtime.LaunchedEffect(Unit) {
        introScale = 1f
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val customPresets by viewModel.presets.collectAsState()
    val isRewriting = viewModel.isRewriting
    val error = viewModel.rewriteError
    val currentText = viewModel.messageText
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .background(
                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f),
                        RoundedCornerShape(2.dp)
                    )
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .scale(animatedIntroScale)
                .padding(horizontal = 24.dp)
                .padding(bottom = 48.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header with dot-matrix layout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(NothingRed, RoundedCornerShape(4.dp))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    NothingDotMatrixText(
                        text = "Essential compose",
                        dotSize = 1.5.dp,
                        charSpacing = 2.dp,
                        activeColor = MaterialTheme.colorScheme.onBackground
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_compose_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val isSuccess = viewModel.rewriteSuccess
            
            // Composing and Success States
            var isFastSpinning by remember { androidx.compose.runtime.mutableStateOf(false) }
            var showCheckmark by remember { androidx.compose.runtime.mutableStateOf(false) }

            androidx.compose.runtime.LaunchedEffect(isSuccess) {
                if (isSuccess) {
                    isFastSpinning = true
                    kotlinx.coroutines.delay(450) // Spin very fast for 450ms
                    isFastSpinning = false
                    showCheckmark = true
                    kotlinx.coroutines.delay(600)
                    onDismiss()
                } else {
                    isFastSpinning = false
                    showCheckmark = false
                }
            }

            // Info text or rewriting HUD
            if (isRewriting || isSuccess) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val infiniteTransition = rememberInfiniteTransition(label = "spin")
                    val normalRotation by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1200, easing = androidx.compose.animation.core.LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "normalRotation"
                    )

                    val fastRotation by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(150, easing = androidx.compose.animation.core.LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "fastRotation"
                    )

                    val rotation = if (isFastSpinning) fastRotation else normalRotation

                    val checkmarkScale by animateFloatAsState(
                        targetValue = if (showCheckmark) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = 0.5f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "checkmarkScale"
                    )

                    val iconScale by animateFloatAsState(
                        targetValue = if (showCheckmark) 0f else 1f,
                        animationSpec = tween(200),
                        label = "iconScale"
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(80.dp)
                            .background(Color(0xFFFFEC00), CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    ) {
                        if (showCheckmark) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Done",
                                modifier = Modifier
                                    .size(44.dp)
                                    .scale(checkmarkScale),
                                tint = Color.Black
                            )
                        } else {
                            Text(
                                text = "*",
                                fontSize = 48.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.Black,
                                modifier = Modifier
                                    .scale(iconScale)
                                    .rotate(rotation)
                                    .offset(y = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (showCheckmark) {
                        NothingDotMatrixText(
                            text = "Done",
                            dotSize = 1.8.dp,
                            charSpacing = 2.dp,
                            activeColor = MaterialTheme.colorScheme.onBackground
                        )
                    } else {
                        val pulseAlpha by infiniteTransition.animateFloat(
                            initialValue = 0.4f,
                            targetValue = 1.0f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(600),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "pulseAlpha"
                        )
                        Box(modifier = Modifier.alpha(pulseAlpha)) {
                            NothingDotMatrixText(
                                text = "Composing",
                                dotSize = 1.8.dp,
                                charSpacing = 2.dp,
                                activeColor = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            } else if (error != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NothingRed.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .background(NothingRed.copy(alpha = 0.05f))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Error",
                        color = NothingRed,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 14.sp
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Direct API Key Entry within Bottom Sheet so user can enter key & retry immediately!
                    var localKeyText by remember { androidx.compose.runtime.mutableStateOf(viewModel.apiKey) }
                    
                    androidx.compose.material3.OutlinedTextField(
                        value = localKeyText,
                        onValueChange = { localKeyText = it },
                        placeholder = { Text("Paste your Gemini API key here", fontSize = 12.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace) },
                        modifier = Modifier.fillMaxWidth().testTag("sheet_api_key_field"),
                        shape = RoundedCornerShape(12.dp),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .background(MaterialTheme.colorScheme.onBackground, RoundedCornerShape(24.dp))
                                .clickable {
                                    viewModel.saveApiKey(localKeyText)
                                    viewModel.runNothingCompose(viewModel.activeComposeAction ?: "Rewrite")
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Save and retry",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.background
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Save & retry",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.background
                            )
                        }

                        Row(
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.onBackground, RoundedCornerShape(24.dp))
                                .clickable {
                                    onDismiss()
                                    viewModel.navigateTo(Screen.Settings)
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Settings",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            } else {
                // Displaying message preview inside sheet
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(16.dp)
                        )
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Current message",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                        fontSize = 11.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = currentText.ifBlank { "(Empty message, type something to rewrite)" },
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // AI Preset Actions Title
            Text(
                text = "AI Preset Actions",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                fontSize = 11.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Actions Grid
            if (customPresets.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    customPresets.forEach { preset ->
                        Row(
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                                    RoundedCornerShape(24.dp)
                                )
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.03f))
                                .clickable(enabled = !isRewriting && currentText.isNotBlank()) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.runNothingCompose(
                                        action = preset.name,
                                        customPrompt = preset.prompt
                                    )
                                }
                                .alpha(if (currentText.isBlank()) 0.4f else 1f)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = getPresetIcon(preset.iconName),
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = preset.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// Icon mapper helper
@Composable
fun getPresetIcon(iconName: String): androidx.compose.ui.graphics.vector.ImageVector {
    return when (iconName.lowercase()) {
        "work" -> Icons.Default.Work
        "chat" -> Icons.Default.Chat
        "email" -> Icons.Default.Email
        "edit" -> Icons.Default.Edit
        "star" -> Icons.Default.Star
        else -> Icons.Default.AutoAwesome
    }
}
