package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.example.ui.components.NothingDotMatrixText
import com.example.ui.screens.ActiveNotification
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ConversationListScreen
import com.example.ui.screens.MainViewModel
import androidx.activity.compose.BackHandler
import com.example.ui.screens.MainViewModelFactory
import com.example.ui.screens.ProfileCardBottomSheet
import com.example.ui.screens.Screen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.EssentialNotesScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.IntroAnimationScreen
import com.example.ui.screens.SmsOnboarding
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NothingRed
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.appdistribution.InterruptionLevel
import com.google.firebase.appdistribution.FirebaseAppDistribution

import com.example.ui.screens.NothingDotsBackground

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: MainViewModel

    private val requestRoleLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            if (::viewModel.isInitialized) {
                viewModel.checkDefaultSmsStatus(applicationContext)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize viewmodel
        viewModel = ViewModelProvider(
            this,
            MainViewModelFactory(applicationContext)
        )[MainViewModel::class.java]

        if (intent != null) {
            viewModel.handleSharedContent(intent)
            
            // Handle Chat Shortcut Navigation
            intent.getStringExtra("chat_id")?.let { chatId ->
                viewModel.navigateTo(Screen.ChatDetail(chatId))
            }
        }

        if (BuildConfig.DEBUG) {
            FirebaseAppDistribution.getInstance().showFeedbackNotification(
                R.string.feedback_notice,
                InterruptionLevel.HIGH
            )
        }

        setContent {
            val isDarkThemeSelected = when (viewModel.themeMode) {
                "Dark" -> true
                "Light" -> false
                else -> isSystemInDarkTheme()
            }

            MyApplicationTheme(darkTheme = isDarkThemeSelected) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        // Orchestrate Screen Routing
                        val screen = viewModel.currentScreen

                        // Global Premium Ambient Dot Grid Background (Nothing OS lab) - Customizable pattern type
                        if (viewModel.globalPatternType == "Nothing Dots") {
                            // Only show if not in Intro to avoid overlap with intro's own background
                            if (screen !is Screen.Intro) {
                                NothingDotsBackground(
                                    dotAlpha = if (isDarkThemeSelected) 0.3f else 0.15f,
                                    glowAlpha = if (isDarkThemeSelected) 0.05f else 0.025f,
                                    particleCount = 200,
                                    pulseEnabled = viewModel.isPulsingEnabled,
                                    dotColor = if (isDarkThemeSelected) Color.White else Color.Black,
                                    glowColor = if (isDarkThemeSelected) Color.White else Color.Black
                                )
                            }
                        } else {
                            AmbientDotGridBackground(
                                patternType = viewModel.globalPatternType,
                                color = MaterialTheme.colorScheme.onBackground,
                                scrollOffset = viewModel.backgroundScrollOffset
                            )
                        }
                        
                        if (screen !is Screen.ConversationList && screen !is Screen.Login && screen !is Screen.Intro && screen !is Screen.Onboarding) {
                            BackHandler {
                                viewModel.navigateTo(Screen.ConversationList)
                            }
                        }

                        when (screen) {
                            is Screen.Intro -> {
                                IntroAnimationScreen(
                                    viewModel = viewModel,
                                    onFinished = {
                                        val nextScreen = if (FirebaseAuth.getInstance().currentUser == null && !viewModel.isGuestMode) {
                                            Screen.Login
                                        } else if (!viewModel.isOnboardingCompleted) {
                                            Screen.Onboarding
                                        } else {
                                            Screen.ConversationList
                                        }
                                        viewModel.navigateTo(nextScreen)
                                    }
                                )
                            }
                            is Screen.Login -> {
                                LoginScreen(viewModel = viewModel)
                            }
                            is Screen.Onboarding -> {
                                SmsOnboarding(viewModel = viewModel, requestDefaultSms = { triggerDefaultSmsRequest() })
                            }
                            is Screen.ConversationList -> {
                                ConversationListScreen(
                                    viewModel = viewModel
                                )
                            }
                            is Screen.ChatDetail -> {
                                ChatScreen(
                                    viewModel = viewModel,
                                    onBack = { viewModel.navigateTo(Screen.ConversationList) }
                                )
                            }
                            is Screen.Settings -> {
                                SettingsScreen(
                                    viewModel = viewModel,
                                    onBack = { viewModel.navigateTo(Screen.ConversationList) }
                                )
                            }
                            is Screen.EssentialNotes -> {
                                EssentialNotesScreen(
                                    viewModel = viewModel,
                                    onBack = { viewModel.navigateTo(Screen.ConversationList) }
                                )
                            }
                            else -> {
                                ConversationListScreen(viewModel = viewModel)
                            }
                        }

                        // Overlay 1: Interactive Heads-Up Quick Reply Notification Banner
                        viewModel.activeNotification?.let { activeNotif ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = innerPadding.calculateTopPadding())
                                    .align(Alignment.TopCenter)
                            ) {
                                QuickReplyNotificationBanner(
                                    notification = activeNotif,
                                    onReply = { text ->
                                        viewModel.replyToNotification(activeNotif.chatId, text)
                                    },
                                    onTapBody = {
                                        viewModel.navigateTo(Screen.ChatDetail(activeNotif.chatId))
                                        viewModel.activeNotification = null
                                    },
                                    onDismiss = {
                                        viewModel.activeNotification = null
                                    }
                                )
                            }
                        }

                        // Overlay 2: Profile Card Bottom Sheet
                        if (viewModel.showProfileCard) {
                            viewModel.selectedProfile?.let { profile ->
                                ProfileCardBottomSheet(
                                    viewModel = viewModel,
                                    profile = profile,
                                    onDismiss = { viewModel.showProfileCard = false }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::viewModel.isInitialized) {
            viewModel.checkDefaultSmsStatus(applicationContext)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (::viewModel.isInitialized) {
            viewModel.handleSharedContent(intent)
            
            // Handle Chat Shortcut Navigation
            intent.getStringExtra("chat_id")?.let { chatId ->
                viewModel.navigateTo(Screen.ChatDetail(chatId))
            }
        }
    }

    private fun triggerDefaultSmsRequest() {
        val roleManager = getSystemService(android.content.Context.ROLE_SERVICE) as? android.app.role.RoleManager
        if (roleManager != null && roleManager.isRoleAvailable(android.app.role.RoleManager.ROLE_SMS)) {
            if (!roleManager.isRoleHeld(android.app.role.RoleManager.ROLE_SMS)) {
                val intent = roleManager.createRequestRoleIntent(android.app.role.RoleManager.ROLE_SMS)
                requestRoleLauncher.launch(intent)
            }
        } else {
            val intent = Intent(android.provider.Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                putExtra(android.provider.Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, packageName)
            }
            requestRoleLauncher.launch(intent)
        }
    }
}


@Composable
fun AmbientDotGridBackground(
    patternType: String,
    color: Color,
    scrollOffset: Float,
    modifier: Modifier = Modifier
) {
    val actualPattern = if (patternType == "None") "Diagonal Dot Grid" else patternType

        Canvas(modifier = modifier.fillMaxSize()) {
            val dotRadius = 1.0.dp.toPx()
            val spacing = when (actualPattern) {
                "Matrix Micro" -> 16.dp.toPx()
                "Diagonal Dot Grid" -> 20.dp.toPx()
                else -> 24.dp.toPx() // "Dot Grid"
            }

            val rows = (size.height / spacing).toInt() + 2
            val cols = (size.width / spacing).toInt() + 1
            val yOffset = (scrollOffset * 0.12f) % spacing

            for (i in -1..rows) {
                for (j in 0..cols) {
                    if (actualPattern == "Diagonal Dot Grid" && Math.abs(i + j) % 2 != 0) continue
                    drawCircle(
                        color = color.copy(alpha = 0.25f),
                        radius = dotRadius,
                        center = Offset(j * spacing, i * spacing - yOffset)
                    )
                }
            }
        }
}

@Composable
fun QuickReplyNotificationBanner(
    notification: ActiveNotification,
    onReply: (String) -> Unit,
    onTapBody: () -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onTapBody),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color.Gray, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(notification.contactName.take(1).uppercase(), color = Color.White)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(notification.contactName, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(notification.messageText, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Quick reply...") },
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (text.isNotBlank()) {
                            onReply(text)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}
