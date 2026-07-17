package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import android.content.ClipboardManager
import android.content.ClipData
import android.content.Context

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import android.os.Build

import android.content.pm.PackageManager
import android.Manifest
import android.media.MediaPlayer
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import androidx.activity.result.PickVisualMediaRequest
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardVoice
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.filled.AutoAwesome
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatEntity
import com.example.data.model.MessageEntity
import com.example.ui.components.NothingDotMatrixText
import com.example.ui.theme.NothingRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.content.Intent

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messages by viewModel.currentMessages.collectAsState()
    val chat = viewModel.activeChat
    val messageInput = viewModel.messageText
    val isContactTyping = viewModel.isContactTyping
    val keyboardController = LocalSoftwareKeyboardController.current

    val coroutineScope = rememberCoroutineScope()
    val sendButtonOffsetY = remember { Animatable(0f) }
    val context = LocalContext.current
    var isSwipingSendButton by remember { mutableStateOf(false) }
    var essentialGlyphBrightness by remember { mutableStateOf(0.85f) }

    // Bottom Sheet triggered state
    var showNothingComposeSheet by remember { mutableStateOf(false) }

    fun createPendingCameraUri(): Uri? {
        return try {
            val imageFile = File(context.cacheDir, "camera_${System.currentTimeMillis()}.jpg").apply {
                createNewFile()
            }
            FileProvider.getUriForFile(context, "${context.packageName}.provider", imageFile).also {
                viewModel.pendingCameraUri = it
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            viewModel.sendMessage(
                text = "Check out this cool image!",
                attachmentType = "IMAGE",
                attachmentPath = it.toString()
            )
            viewModel.attachmentPickerVisible = false
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.startVoiceRecording()
        }
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        val granted = permissions[Manifest.permission.READ_MEDIA_IMAGES] == true || permissions[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        if (granted) {
            imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && viewModel.pendingCameraUri != null) {
            viewModel.sendMessage(
                text = "",
                attachmentType = "IMAGE",
                attachmentPath = viewModel.pendingCameraUri.toString()
            )
            viewModel.pendingCameraUri = null
            viewModel.attachmentPickerVisible = false
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            createPendingCameraUri()?.let { uri ->
                cameraLauncher.launch(uri)
            }
        }
    }
    
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            viewModel.sendMessage(
                text = "File attachment",
                attachmentType = "FILE",
                attachmentPath = it.toString()
            )
        }
    }
    
    val videoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            viewModel.sendMessage(
                text = "Check out this cool video!",
                attachmentType = "VIDEO",
                attachmentPath = it.toString()
            )
            viewModel.attachmentPickerVisible = false
        }
    }

    fun launchImagePicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED) {
                imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } else {
                mediaPermissionLauncher.launch(arrayOf(Manifest.permission.READ_MEDIA_IMAGES))
            }
        } else {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
                imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } else {
                mediaPermissionLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
            }
        }
    }

    fun launchVideoPicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED) {
                videoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            } else {
                mediaPermissionLauncher.launch(arrayOf(Manifest.permission.READ_MEDIA_VIDEO))
            }
        } else {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
                videoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            } else {
                mediaPermissionLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
            }
        }
    }

    // Message action menus
    var messageMenuTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var reactionPanelTarget by remember { mutableStateOf<MessageEntity?>(null) }

    val lazyListState = rememberLazyListState()

    LaunchedEffect(lazyListState) {
        snapshotFlow {
            lazyListState.firstVisibleItemIndex * 300f + lazyListState.firstVisibleItemScrollOffset
        }.collect { offset ->
            viewModel.backgroundScrollOffset = offset
        }
    }

    // Auto scroll to bottom when new messages arrive
    LaunchedEffect(messages.size, isContactTyping) {
        if (messages.isNotEmpty()) {
            lazyListState.animateScrollToItem(messages.size - 1)
        }
    }

    if (chat == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No active conversation.")
        }
        return
    }

    val haptic = LocalHapticFeedback.current
    
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0), // Handle insets manually to fill screen
        topBar = {
            // 1. Sleek Navigation Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Mini monochrome avatar
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { viewModel.openContactInfo(chat.contactPhone) }
                        .background(if (chat.contactPhotoUri != null) Color.Transparent else Color(chat.avatarColor))
                        .border(
                            1.dp,
                            if (viewModel.isSchedulingMode) NothingRed else MaterialTheme.colorScheme.outline,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (chat.contactPhotoUri != null) {
                        AsyncImage(
                            model = chat.contactPhotoUri,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    } else if (chat.contactName != chat.contactPhone) {
                        Text(
                            text = chat.contactName.take(1).uppercase(),
                            fontSize = 14.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { viewModel.openContactInfo(chat.contactPhone) }
                ) {
                    Text(
                        text = chat.contactName,
                        fontSize = 15.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    if (isContactTyping) {
                        Text(
                            text = "typing...",
                            fontSize = 11.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            color = NothingRed,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                    }
                }

                var showCustomizeDialog by remember { mutableStateOf(false) }

                IconButton(
                    onClick = { showCustomizeDialog = true },
                    modifier = Modifier.testTag("customize_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Customize Chat",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (showCustomizeDialog) {
                    CustomizeChatDialog(
                        chat = chat,
                        onDismiss = { showCustomizeDialog = false },
                        onSave = { colorHex, patternType ->
                            viewModel.updateChatCustomization(chat.id, colorHex, patternType)
                            showCustomizeDialog = false
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (chat.customBgColorHex != null) {
                        Color(android.graphics.Color.parseColor(chat.customBgColorHex))
                    } else {
                        Color.Transparent
                    }
                )
        ) {
            if (chat.customPatternType != null && chat.customPatternType != "None") {
                CustomPatternBackground(
                    patternType = chat.customPatternType,
                    color = MaterialTheme.colorScheme.onBackground,
                    scrollOffset = viewModel.backgroundScrollOffset
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                // 2. Chat messages viewport
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item { Spacer(modifier = Modifier.height(12.dp)) }

                    if (messages.isEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "NO MESSAGES YET. START THE CONVERSATION.",
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    items(messages, key = { it.id }) { message ->
                        val isMe = message.senderId == "me"

                        MessageBubble(
                            message = message,
                            isMe = isMe,
                            onLongClick = {
                                reactionPanelTarget = message
                                messageMenuTarget = message
                            },
                            onReplySwipe = {
                                viewModel.replyToMessage = message
                            }
                        )
                    }

                    if (isContactTyping) {
                        item {
                            TypingIndicatorBubble()
                        }
                    }

                    item { Spacer(modifier = Modifier.height(20.dp)) }
                }

                // 3. Optional Reply Header
                if (viewModel.replyToMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Default.Reply,
                            contentDescription = "Reply",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Replying to message",
                                fontSize = 11.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = viewModel.replyToMessage!!.text,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = { viewModel.replyToMessage = null }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancel Reply",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // 4. Attachment Drawer (Real simulation picker)
                AnimatedVisibility(
                    visible = viewModel.attachmentPickerVisible,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                ) {
                    AttachmentPickerWidget(
                        onSelectImage = { imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onSelectVideo = { videoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        onSelectGif = { imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onSelectFile = { fileLauncher.launch("*/*") },
                        onTakePhoto = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                createPendingCameraUri()?.let { uri ->
                                    cameraLauncher.launch(uri)
                                }
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        onClose = { viewModel.attachmentPickerVisible = false }
                    )
                }

                // Interactive Essential Glyph Panel revealed when swiping Send Button up
                val density = LocalDensity.current
                val dragThreshold = with(density) { -90.dp.toPx() }
                val currentSwipeProgress = (sendButtonOffsetY.value / dragThreshold).coerceIn(0f, 1f)

                // 5. Input Control Panel (Normal vs Recording)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.9f))
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    if (viewModel.isRecording || viewModel.hasRecordingPreview) {
                        // Dynamic Voice Recorder UI HUD
                        VoiceRecorderPanel(viewModel)
                    } else {
                        // Classic text input pane with long-press Essential Compose launcher
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { viewModel.attachmentPickerVisible = !viewModel.attachmentPickerVisible },
                                modifier = Modifier.testTag("attach_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Attach",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            // Asymmetrical Custom Text Field Input
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(24.dp)
                                    )
                                    .background(
                                        MaterialTheme.colorScheme.surface,
                                        RoundedCornerShape(24.dp)
                                    )
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                if (messageInput.isEmpty()) {
                                    Text(
                                        text = "Type messages or long-press send...",
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f)
                                    )
                                }
                                BasicTextField(
                                    value = messageInput,
                                    onValueChange = { viewModel.messageText = it },
                                    textStyle = TextStyle(
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontSize = 14.sp
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("chat_input_text_field")
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Send Button with tactile swipe-up to Essential Compose AI and essential panel
                            val isInputEmpty = messageInput.trim().isEmpty()
                            val isSlidUp = sendButtonOffsetY.value < dragThreshold / 2f
                            val buttonBgColor = if (isSlidUp) Color(0xFFFFC000) else MaterialTheme.colorScheme.onBackground
                            val iconColor = if (isSlidUp) Color.Black else MaterialTheme.colorScheme.background

                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .offset { androidx.compose.ui.unit.IntOffset(0, sendButtonOffsetY.value.toInt()) }
                                    .clip(CircleShape)
                                    .background(buttonBgColor)
                                    .pointerInput(isInputEmpty, viewModel.isAiEnabled) {
                                        if (!viewModel.isAiEnabled) return@pointerInput
                                        detectVerticalDragGestures(
                                            onDragStart = { isSwipingSendButton = true },
                                            onDragEnd = {
                                                isSwipingSendButton = false
                                                if (sendButtonOffsetY.value <= dragThreshold) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    keyboardController?.hide()
                                                    showNothingComposeSheet = true
                                                }
                                                coroutineScope.launch {
                                                    sendButtonOffsetY.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 320f))
                                                }
                                            },
                                            onDragCancel = {
                                                isSwipingSendButton = false
                                                coroutineScope.launch {
                                                    sendButtonOffsetY.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 320f))
                                                }
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                val target = (sendButtonOffsetY.value + dragAmount).coerceIn(dragThreshold * 1.3f, 0f)
                                                coroutineScope.launch {
                                                    sendButtonOffsetY.snapTo(target)
                                                }
                                            }
                                        )
                                    }
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (isInputEmpty) {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                                viewModel.startVoiceRecording()
                                            } else {
                                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        } else {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.sendMessage()
                                        }
                                    }
                                    .testTag("send_or_voice_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSlidUp) {
                                    NothingAsteriskLogo(
                                        color = Color.Black,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else if (isInputEmpty) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = "Voice Message",
                                        tint = iconColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send Message",
                                        tint = iconColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Action & Reaction Overlay Dialog
            if (messageMenuTarget != null) {
                MessageActionsOverlay(
                    message = messageMenuTarget!!,
                    onReaction = { reaction ->
                        viewModel.addReaction(messageMenuTarget!!, reaction)
                        messageMenuTarget = null
                    },
                    onDelete = {
                        viewModel.deleteMessage(messageMenuTarget!!)
                        messageMenuTarget = null
                    },
                    onCopyText = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        val clip = ClipData.newPlainText("Message Text", messageMenuTarget!!.text)
                        clipboard.setPrimaryClip(clip)
                        messageMenuTarget = null
                    },
                    onDismiss = { messageMenuTarget = null }
                )
            }

            // 7. Essential Compose Bottom Sheet
            if (showNothingComposeSheet) {
                EssentialComposeBottomSheet(
                    viewModel = viewModel,
                    onDismiss = { showNothingComposeSheet = false }
                )
            }
        }
    }
}

// Asymmetrical Custom Speech Bubbles (Nothing OS Style)
@Composable
fun MessageBubble(
    message: MessageEntity,
    isMe: Boolean,
    onLongClick: () -> Unit,
    onReplySwipe: () -> Unit
) {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    val timeStr = sdf.format(Date(message.timestamp))
    val context = LocalContext.current

    var offsetX by remember { mutableStateOf(0f) }
    val animatedOffsetX by animateFloatAsState(targetValue = offsetX)

    val bubbleShape = if (isMe) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        if (dragAmount > 0) { // Only swipe right
                            offsetX = (offsetX + dragAmount).coerceAtMost(80f)
                        }
                    },
                    onDragEnd = {
                        if (offsetX >= 70f) {
                            onReplySwipe()
                        }
                        offsetX = 0f
                    },
                    onDragCancel = { offsetX = 0f }
                )
            }
    ) {
        if (offsetX > 0) {
            Icon(
                imageVector = Icons.AutoMirrored.Default.Reply,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
                    .size(24.dp)
                    .alpha((offsetX / 80f).coerceIn(0f, 1f)),
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { androidx.compose.ui.unit.IntOffset(animatedOffsetX.toInt(), 0) }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = { onLongClick() }
                    )
                },
            horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
        ) {
            Column(
                horizontalAlignment = if (isMe) Alignment.End else Alignment.Start,
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                // Reply context inside bubble
                if (message.replyToText != null) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .background(
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f),
                                RoundedCornerShape(8.dp)
                            )
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Column {
                            Text(
                                text = "Replying:",
                                fontSize = 9.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = message.replyToText,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Main Message Content
                Card(
                    shape = bubbleShape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isMe) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isMe) Color.Transparent else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.animateContentSize()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        // Attachment render if exists
                        when (message.attachmentType) {
                            "IMAGE" -> {
                                Box(
                                    modifier = Modifier
                                        .size(200.dp, 120.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.DarkGray)
                                        .border(1.dp, Color.LightGray, RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!message.attachmentPath.isNullOrBlank()) {
                                        AsyncImage(
                                            model = message.attachmentPath,
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                    } else {
                                        Text("IMAGE", color = Color.White)
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            "FILE" -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Color.Black.copy(alpha = 0.1f),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AttachFile,
                                        contentDescription = null,
                                        tint = if (isMe) Color.Black else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = message.text,
                                        fontSize = 12.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        color = if (isMe) Color.Black else Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            "VOICE" -> {
                                VoiceBubblePlayer(message = message, isMe = isMe)
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            "VIDEO" -> {
                                Box(
                                    modifier = Modifier
                                        .size(200.dp, 120.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.Black),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Video", tint = Color.White)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            "GIF" -> {
                                Box(
                                    modifier = Modifier
                                        .size(200.dp, 120.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.DarkGray),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("GIF", color = Color.White)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }

                        if (message.attachmentType != "FILE" && message.attachmentType != "VOICE") {
                            val background = MaterialTheme.colorScheme.background
                            val onBackground = MaterialTheme.colorScheme.onBackground
                            val primaryColor = MaterialTheme.colorScheme.primary
                            val annotatedString = remember(message.text, isMe, background, onBackground, primaryColor) {
                                buildAnnotatedString {
                                    append(message.text)
                                    // 2FA code detection
                                    val regex2fa = "\\b\\d{6,8}\\b".toRegex()
                                    if (message.text.contains("code", ignoreCase = true) || message.text.contains("authentication", ignoreCase = true) || message.text.contains("2factor", ignoreCase = true)) {
                                        regex2fa.findAll(message.text).forEach { matchResult ->
                                            addStyle(
                                                style = SpanStyle(
                                                    textDecoration = TextDecoration.Underline,
                                                    color = if (isMe) background else onBackground
                                                ),
                                                start = matchResult.range.first,
                                                end = matchResult.range.last + 1
                                            )
                                            addStringAnnotation(
                                                tag = "2fa_code",
                                                annotation = matchResult.value,
                                                start = matchResult.range.first,
                                                end = matchResult.range.last + 1
                                            )
                                        }
                                    }
                                    
                                    // URL detection
                                    val urlRegex = "(https?://[\\w\\d\\.#\\?\\/&\\%\\=\\-\\~]+)".toRegex()
                                    urlRegex.findAll(message.text).forEach { matchResult ->
                                        addStyle(
                                            style = SpanStyle(
                                                textDecoration = TextDecoration.Underline,
                                                color = if (isMe) background else primaryColor
                                            ),
                                            start = matchResult.range.first,
                                            end = matchResult.range.last + 1
                                        )
                                        addStringAnnotation(
                                            tag = "url",
                                            annotation = matchResult.value,
                                            start = matchResult.range.first,
                                            end = matchResult.range.last + 1
                                        )
                                    }
                                }
                            }
                            
                            var layoutResult by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
                            
                            Text(
                                text = annotatedString,
                                style = TextStyle(
                                    fontSize = 14.sp,
                                    color = if (isMe) background else onBackground
                                ),
                                onTextLayout = { layoutResult = it },
                                modifier = Modifier.pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { offset ->
                                            layoutResult?.let { layout ->
                                                val position = layout.getOffsetForPosition(offset)
                                                annotatedString.getStringAnnotations(tag = "2fa_code", start = position, end = position)
                                                    .firstOrNull()?.let { annotation ->
                                                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                                                        clipboard.setPrimaryClip(ClipData.newPlainText("2FA Code", annotation.item))
                                                    }
                                                annotatedString.getStringAnnotations(tag = "url", start = position, end = position)
                                                    .firstOrNull()?.let { annotation ->
                                                        try {
                                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(annotation.item))
                                                            context.startActivity(intent)
                                                        } catch (e: Exception) {}
                                                    }
                                            }
                                        },
                                        onLongPress = { offset ->
                                            layoutResult?.let { layout ->
                                                val position = layout.getOffsetForPosition(offset)
                                                annotatedString.getStringAnnotations(tag = "url", start = position, end = position)
                                                    .firstOrNull()?.let { annotation ->
                                                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                                                        clipboard.setPrimaryClip(ClipData.newPlainText("Link", annotation.item))
                                                        // Haptic feedback for copy
                                                    } ?: onLongClick() // Fallback to message menu
                                            }
                                        }
                                    )
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = timeStr,
                                fontSize = 9.sp,
                                color = if (isMe) {
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                }
                            )
                            if (isMe) {
                                Spacer(modifier = Modifier.width(4.dp))
                                val statusIcon = when (message.status) {
                                    "READ" -> Icons.Default.DoneAll
                                    "DELIVERED" -> Icons.Default.DoneAll
                                    "FAILED" -> Icons.Default.ErrorOutline
                                    else -> Icons.Default.Done // "SENT"
                                }
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = message.status,
                                    modifier = Modifier.size(10.dp),
                                    tint = MaterialTheme.colorScheme.background.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }

                // Reactions capsule below bubble
                if (message.reactions.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        message.reactions.split(",").forEach { react ->
                            Box(
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(text = react, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// Custom Speech Bubble Voice Player inside chats
@Composable
fun VoiceBubblePlayer(message: MessageEntity, isMe: Boolean) {
    val context = LocalContext.current
    var isPlaying by remember(message.id) { mutableStateOf(false) }
    var progress by remember(message.id) { mutableStateOf(0f) }
    var mediaPlayer by remember(message.id) { mutableStateOf<MediaPlayer?>(null) }
    var durationMs by remember(message.id) { mutableStateOf(0L) }

    DisposableEffect(message.id) {
        onDispose {
            mediaPlayer?.release()
        }
    }

    LaunchedEffect(isPlaying, mediaPlayer, message.id) {
        while (isPlaying && mediaPlayer != null) {
            val current = mediaPlayer?.currentPosition ?: 0
            val total = (mediaPlayer?.duration?.takeIf { it > 0 } ?: durationMs.toInt()).toFloat()
            progress = if (total > 0f) current.toFloat() / total else 0f
            delay(100)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                if (message.attachmentPath.isNullOrBlank()) return@IconButton
                if (isPlaying) {
                    mediaPlayer?.pause()
                    isPlaying = false
                } else {
                    mediaPlayer?.release()
                    mediaPlayer = MediaPlayer().apply {
                        try {
                            val path = message.attachmentPath ?: ""
                            if (path.startsWith("content://") || path.startsWith("file://")) {
                                setDataSource(context, Uri.parse(path))
                            } else {
                                setDataSource(path)
                            }
                            setOnPreparedListener { player ->
                                durationMs = player.duration.toLong().coerceAtLeast(1L)
                                player.start()
                                isPlaying = true
                            }
                            setOnCompletionListener {
                                isPlaying = false
                                progress = 1f
                                mediaPlayer?.release()
                                mediaPlayer = null
                            }
                            prepareAsync()
                        } catch (_: Exception) {
                            isPlaying = false
                        }
                    }
                }
            },
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = null,
                tint = if (isMe) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Simulated voice scrubbing bar
        Slider(
            value = progress,
            onValueChange = {
                progress = it
                val total = durationMs.coerceAtLeast(1L)
                mediaPlayer?.seekTo((it * total.toFloat()).toInt())
            },
            modifier = Modifier
                .weight(1f)
                .height(20.dp),
            colors = SliderDefaults.colors(
                thumbColor = if (isMe) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                activeTrackColor = if (isMe) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                inactiveTrackColor = (if (isMe) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground).copy(alpha = 0.2f)
            )
        )

        Spacer(modifier = Modifier.width(6.dp))

        Text(
            text = "${message.voiceDurationSec / 60}:${String.format(Locale.getDefault(), "%02d", message.voiceDurationSec % 60)}",
            fontSize = 11.sp,
            color = if (isMe) MaterialTheme.colorScheme.background.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onBackground
        )
    }
}

// Live Voice Recording Panel with waveform visualization, pause/resume, scrubbing and send
@Composable
fun VoiceRecorderPanel(viewModel: MainViewModel) {
    val duration = viewModel.recordingDurationSec
    val isPaused = viewModel.isRecordingPaused
    val hasPreview = viewModel.hasRecordingPreview
    val isPlaying = viewModel.isPlayingPreview
    val playbackProgress = viewModel.previewPlaybackProgress
    val waveform = viewModel.recordingWaveform.value

    val durationString = String.format(Locale.getDefault(), "%02d:%02d", duration / 60, duration % 60)

    Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Recording status indicator dot (Trademark Nothing Red)
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (hasPreview) Color.LightGray else NothingRed)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasPreview) "Preview recording" else "Recording voice",
                    fontSize = 10.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Text(
                text = durationString,
                fontSize = 14.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 2. Waveform Visualization on Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (hasPreview) {
                // Interactive playback preview seek slider
                Slider(
                    value = playbackProgress,
                    onValueChange = { viewModel.scrubVoicePreview(it) },
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.onBackground,
                        activeTrackColor = MaterialTheme.colorScheme.onBackground,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline
                    )
                )
            } else {
                // Live Waveform visual animation
                val barColor = MaterialTheme.colorScheme.onBackground
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val lineSpacing = 8.dp.toPx()
                    val lineWidth = 3.5.dp.toPx()
                    val maxLineHeight = size.height * 0.85f
                    val center = size.height / 2f

                    // Draw amplitude bars
                    val visibleBars = waveform.takeLast((size.width / lineSpacing).toInt())
                    visibleBars.forEachIndexed { index, amplitude ->
                        val x = index * lineSpacing + lineSpacing / 2f
                        val h = amplitude * maxLineHeight
                        drawLine(
                            color = if (isPaused) Color.Gray else barColor,
                            start = Offset(x, center - h / 2f),
                            end = Offset(x, center + h / 2f),
                            strokeWidth = lineWidth,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3. Audio Recorder Control Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Delete action
            IconButton(
                onClick = { viewModel.deleteRecording() },
                modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Delete memo",
                    tint = NothingRed
                )
            }

            // Central Play/Pause or Pause/Resume
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (hasPreview) {
                    // Playback Preview Play/Pause
                    IconButton(
                        onClick = {
                            if (isPlaying) viewModel.pauseVoicePreview() else viewModel.playVoicePreview()
                        },
                        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause Preview",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    // Continue Recording button
                    Button(
                        onClick = {
                            viewModel.resumeVoiceRecording()
                            // turn off preview status to jump back to recording
                            viewModel.hasRecordingPreview = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardVoice,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "RESUME",
                            fontSize = 11.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        )
                    }
                } else {
                    // Active recording Pause/Resume toggle
                    IconButton(
                        onClick = {
                            if (isPaused) viewModel.resumeVoiceRecording() else viewModel.pauseVoiceRecording()
                        },
                        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = "Pause recording",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    // Stop recording to enter preview
                    Button(
                        onClick = { viewModel.stopVoiceRecording() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onBackground),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            text = "Stop",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.background,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        )
                    }
                }
            }

            // Send voice message action
            IconButton(
                onClick = {
                    if (hasPreview) {
                        viewModel.sendVoiceMessage()
                    } else {
                        // stop and send immediately
                        viewModel.stopVoiceRecording()
                        viewModel.sendVoiceMessage()
                    }
                },
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.onBackground, CircleShape)
                    .size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Send,
                    contentDescription = "Send audio memo",
                    tint = MaterialTheme.colorScheme.background,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

// Simulated active Typing Indicator
@Composable
fun TypingIndicatorBubble() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        Card(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(modifier = Modifier.padding(14.dp)) {
                Box(modifier = Modifier.size(6.dp).background(NothingRed, CircleShape))
                Spacer(modifier = Modifier.width(4.dp))
                Box(modifier = Modifier.size(6.dp).background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f), CircleShape))
                Spacer(modifier = Modifier.width(4.dp))
                Box(modifier = Modifier.size(6.dp).background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f), CircleShape))
            }
        }
    }
}

// Media attachment pick list drawer
@Composable
fun AttachmentPickerWidget(
    onSelectImage: () -> Unit,
    onSelectVideo: () -> Unit,
    onSelectGif: () -> Unit,
    onSelectFile: () -> Unit,
    onTakePhoto: () -> Unit,
    onClose: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ATTACH MEDIA",
                    fontSize = 11.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(onClick = onClose) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .clickable(onClick = onSelectImage)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        NothingDotMatrixText(text = "Photo", dotSize = 1.dp, charSpacing = 1.dp, activeColor = MaterialTheme.colorScheme.onBackground)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .clickable(onClick = onTakePhoto)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        NothingDotMatrixText(text = "Cam", dotSize = 1.dp, charSpacing = 1.dp, activeColor = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .clickable(onClick = onSelectGif)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        NothingDotMatrixText(text = "Gif", dotSize = 1.dp, charSpacing = 1.dp, activeColor = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }
    }
}

// Dialogue overlay for reactions and action options
@Composable
fun MessageActionsOverlay(
    message: MessageEntity,
    onReaction: (String) -> Unit,
    onDelete: () -> Unit,
    onCopyText: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .width(280.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Reactions",
                    fontSize = 10.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val emojis = listOf("❤️", "👍", "🔥", "😂", "😮")
                    emojis.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onReaction(emoji) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 18.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "ACTIONS",
                    fontSize = 10.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onCopyText)
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Add, // Placeholder for Copy
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = "Copy Message Text", color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDelete)
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = NothingRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = "Delete Message", color = NothingRed, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = "Forward Message", color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun CustomPatternBackground(
    patternType: String,
    color: Color,
    scrollOffset: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val dotRadius = 1.0.dp.toPx()
        val spacing = when (patternType) {
            "Matrix Micro" -> 16.dp.toPx()
            "Diagonal Dot Grid" -> 20.dp.toPx()
            else -> 24.dp.toPx() // "Tiny Dot Grid"
        }
        val paintColor = color.copy(alpha = 0.22f)
        val yOffset = (scrollOffset * 0.12f) % spacing

        if (patternType == "Diagonal Dot Grid") {
            var x = 0f
            var row = -1
            var startY = -spacing
            while (x < size.width + spacing) {
                var y = startY - yOffset
                while (y < size.height + spacing) {
                    val xOffset = if (Math.abs(row) % 2 == 0) 0f else spacing / 2f
                    drawCircle(
                        color = paintColor,
                        radius = dotRadius,
                        center = Offset(x + xOffset, y)
                    )
                    y += spacing
                }
                x += spacing
                row++
            }
        } else {
            var x = 0f
            while (x < size.width) {
                var y = -spacing - yOffset
                while (y < size.height) {
                    drawCircle(
                        color = paintColor,
                        radius = dotRadius,
                        center = Offset(x, y)
                    )
                    y += spacing
                }
                x += spacing
            }
        }
    }
}

@Composable
fun CustomizeChatDialog(
    chat: ChatEntity,
    onDismiss: () -> Unit,
    onSave: (colorHex: String?, patternType: String?) -> Unit
) {
    var selectedColorHex by remember { mutableStateOf<String?>(chat.customBgColorHex) }
    var selectedPattern by remember { mutableStateOf<String>(chat.customPatternType ?: "None") }

    val colors = listOf(
        Pair("Default", null),
        Pair("Cosmic Crimson", "#1A0505"),
        Pair("Slate Shadow", "#0D0E11"),
        Pair("Obsidian Olive", "#06140E"),
        Pair("Asphalt", "#1B1C1F")
    )

    val patterns = listOf("None", "Tiny Dot Grid", "Matrix Micro", "Diagonal Dot Grid")

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, MaterialTheme.colorScheme.onBackground, RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth()
            ) {
                NothingDotMatrixText(
                    text = "Customize chat",
                    dotSize = 1.5.dp,
                    charSpacing = 1.5.dp,
                    activeColor = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Background Color Title
                Text(
                    text = "BACKGROUND STYLE",
                    fontSize = 11.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Colors Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    colors.forEach { (name, hex) ->
                        val isSelected = selectedColorHex == hex
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hex != null) Color(android.graphics.Color.parseColor(hex))
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    if (isSelected) 2.dp else 1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline,
                                    CircleShape
                                )
                                .clickable { selectedColorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(NothingRed, CircleShape)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Patterns Selection Title
                Text(
                    text = "DOT-MATRIX PATTERNS",
                    fontSize = 11.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Pattern options
                patterns.forEach { pattern ->
                    val isSelected = selectedPattern == pattern
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPattern = pattern }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .border(1.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                .padding(3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.onBackground, CircleShape)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = pattern.uppercase(),
                            fontSize = 12.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            color = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, MaterialTheme.colorScheme.onBackground, RoundedCornerShape(20.dp)),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text("Cancel", fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    }

                    Button(
                        onClick = {
                            onSave(selectedColorHex, selectedPattern)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, MaterialTheme.colorScheme.onBackground, RoundedCornerShape(20.dp)),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text("Save", fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

@Composable
fun NothingAsteriskLogo(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.width * 0.42f
        val strokeWidth = 3.5.dp.toPx()
        val numPoints = 8
        for (i in 0 until numPoints) {
            val angle = (i * 360f / numPoints) * (Math.PI / 180f)
            val endX = center.x + radius * Math.cos(angle).toFloat()
            val endY = center.y + radius * Math.sin(angle).toFloat()
            drawLine(
                color = color,
                start = center,
                end = Offset(endX, endY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}
