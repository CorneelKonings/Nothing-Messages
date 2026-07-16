package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import kotlinx.coroutines.launch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import coil.compose.AsyncImage
import com.example.data.model.ChatEntity
import com.example.ui.components.NothingDotMatrixText
import com.example.ui.theme.NothingRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationListScreen(viewModel: MainViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = LocalHapticFeedback.current
    val chats by viewModel.chats.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    val deviceContacts by viewModel.deviceContacts.collectAsState()
    val myProfile by viewModel.myProfile.collectAsState()

    var showStartChatDialog by remember { mutableStateOf(false) }

    // Use a vertical drag gesture to trigger new chat 
    val pullToComposeOffset = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val maxPullOffset = with(LocalDensity.current) { 150.dp.toPx() }

    Scaffold(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        containerColor = Color.Transparent,
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NothingDotMatrixText(
                        text = if (showArchived) "Archived" else "Messages",
                        dotSize = 2.dp,
                        charSpacing = 2.dp,
                        activeColor = MaterialTheme.colorScheme.onBackground
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showArchived = !showArchived }) {
                            Icon(Icons.Default.Archive, contentDescription = "Archive", tint = if (showArchived) NothingRed else MaterialTheme.colorScheme.onBackground)
                        }
                        IconButton(onClick = { viewModel.navigateTo(Screen.Settings) }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onBackground)
                        }
                        // Profile Picture instead of search button
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (myProfile?.contactPhotoUri != null) Color.Transparent else Color(myProfile?.avatarColor ?: 0xFF000000.toInt()))
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable {
                                    viewModel.selectedProfile = myProfile
                                    viewModel.showProfileCard = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (myProfile?.contactPhotoUri != null) {
                                AsyncImage(
                                    model = myProfile!!.contactPhotoUri,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = (myProfile?.contactName ?: "C").take(1).uppercase(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Search bar stays (always visible or at least when not searching)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    placeholder = { Text("Search messages...") },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    singleLine = true,
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        } else {
                            Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground.copy(0.4f))
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    viewModel.loadContacts()
                    showStartChatDialog = true 
                },
                containerColor = NothingRed,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Edit, contentDescription = "New Chat")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, dragAmount ->
                            coroutineScope.launch {
                                val newOffset = (pullToComposeOffset.value + dragAmount).coerceIn(0f, maxPullOffset)
                                pullToComposeOffset.snapTo(newOffset)
                            }
                        },
                        onDragEnd = {
                            if (pullToComposeOffset.value > maxPullOffset * 0.7f) {
                                viewModel.loadContacts()
                                showStartChatDialog = true
                            }
                            coroutineScope.launch {
                                pullToComposeOffset.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 400f))
                            }
                        }
                    )
                }
        ) {
            val listState = rememberLazyListState()
            LaunchedEffect(listState) {
                snapshotFlow {
                    listState.firstVisibleItemIndex * 300f + listState.firstVisibleItemScrollOffset
                }.collect { offset ->
                    viewModel.backgroundScrollOffset = offset
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, pullToComposeOffset.value.toInt()) },
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!showArchived && searchQuery.isBlank()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                                .clickable {
                                    android.widget.Toast.makeText(context, "Nothing Web Client is coming soon!", android.widget.Toast.LENGTH_SHORT).show()
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = NothingRed
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Web Client",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Access your messages and essential notes directly from your browser.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                                )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .background(NothingRed, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "COMING SOON",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                var displayChats = chats.filter { chat -> chat.isArchived == showArchived && (searchQuery.isBlank() || chat.contactName.contains(searchQuery, ignoreCase = true) || chat.lastMessage.contains(searchQuery, ignoreCase = true)) }
                
                if (!viewModel.essentialNotesEnabled) {
                    displayChats = displayChats.filter { it.id != "essential_notes" }
                }
                
                // Ensure Essential Notes is always at the absolute top of the conversation list
                if (!showArchived && viewModel.essentialNotesEnabled) {
                    val notesChat = displayChats.find { it.id == "essential_notes" }
                    if (notesChat != null) {
                        displayChats = listOf(notesChat) + displayChats.filter { it.id != "essential_notes" }
                    }
                }
                
                if (displayChats.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No messages",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)
                            )
                        }
                    }
                } else {
                    items(displayChats) { chat ->
                        ConversationItem(
                            chat = chat,
                            onClick = {
                                if (chat.id == "essential_notes") {
                                    viewModel.navigateTo(Screen.EssentialNotes)
                                } else {
                                    viewModel.navigateTo(Screen.ChatDetail(chat.id))
                                }
                            },
                            onLongClick = {
                                if (chat.id != "essential_notes") {
                                    viewModel.togglePinChat(chat)
                                }
                            },
                            onArchiveClick = {
                                if (chat.id != "essential_notes") {
                                    viewModel.toggleArchiveChat(chat)
                                }
                            },
                            onAvatarClick = {
                                if (chat.id == "essential_notes") {
                                    viewModel.navigateTo(Screen.EssentialNotes)
                                } else {
                                    viewModel.openContactInfo(chat.contactPhone)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showStartChatDialog) {
        StartConversationDialog(
            onDismiss = { showStartChatDialog = false },
            onChatCreated = { name, phone, photo, email, address ->
                viewModel.createNewChat(name, phone, photo, email, address)
                showStartChatDialog = false
            },
            deviceContacts = deviceContacts
        )
    }

    if (viewModel.showStartChatDialogFromShare) {
        StartConversationDialog(
            onDismiss = { viewModel.showStartChatDialogFromShare = false },
            onChatCreated = { name, phone, photo, email, address ->
                viewModel.createNewChat(name, phone, photo, email, address)
                viewModel.showStartChatDialogFromShare = false

                coroutineScope.launch {
                    kotlinx.coroutines.delay(250)
                    viewModel.sendMessage(
                        text = if (viewModel.sharedMediaType == "IMAGE") "Sent a photo" else "Sent a file",
                        attachmentType = viewModel.sharedMediaType,
                        attachmentPath = viewModel.sharedMediaUri?.toString()
                    )
                    viewModel.sharedMediaUri = null
                    viewModel.sharedMediaType = "NONE"
                }
            },
            deviceContacts = deviceContacts
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationItem(
    chat: ChatEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onArchiveClick: () -> Unit,
    onAvatarClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val dateString = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(chat.lastMessageTime))
    val density = LocalDensity.current
    val offsetX = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val archiveThreshold = with(density) { -80.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
                // Swipe Archive Indicator Background
                // Only visible when swiping left
                if (offsetX.value < 0 && chat.id != "essential_notes") {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(horizontal = 4.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(NothingRed.copy(alpha = 0.15f))
                            .border(1.dp, NothingRed.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                            .padding(end = 24.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SWIPE TO ARCHIVE",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = NothingRed
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.Archive,
                                contentDescription = "Archive",
                                tint = NothingRed,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(if (chat.id == "essential_notes") 0 else offsetX.value.toInt(), 0) }
                .then(
                    if (chat.id == "essential_notes") Modifier else Modifier.pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (offsetX.value <= archiveThreshold) {
                                    onArchiveClick()
                                }
                                coroutineScope.launch {
                                    offsetX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 400f))
                                }
                            },
                            onDragCancel = {
                                coroutineScope.launch {
                                    offsetX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 400f))
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val target = (offsetX.value + dragAmount).coerceAtMost(0f)
                                coroutineScope.launch {
                                    offsetX.snapTo(target)
                                }
                            }
                        )
                    }
                )
                .border(
                    1.dp,
                    if (chat.unreadCount > 0) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(20.dp)
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        // In a real app, this would show a context menu
                    }
                )
                .testTag("chat_item_${chat.id}"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { onAvatarClick() }
                    .background(
                        if (chat.id == "essential_notes") Color(0xFFFFEC00)
                        else if (chat.contactPhotoUri != null) Color.Transparent
                        else Color(chat.avatarColor)
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (chat.id == "essential_notes") {
                    coil.compose.AsyncImage(
                        model = "https://i.ibb.co/zTxRvtqm/705c709b-b3ac-4cd9-9d9f-e80d1555b3eb.jpg",
                        contentDescription = "Essential Notes",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else if (chat.contactPhotoUri != null) {
                    AsyncImage(
                        model = chat.contactPhotoUri,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else if (chat.contactName != chat.contactPhone) {
                    Text(
                        text = chat.contactName.take(1).uppercase(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = chat.contactName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (chat.isPinned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = chat.lastMessage,
                    fontSize = 13.sp,
                    color = if (chat.unreadCount > 0) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.secondary,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = dateString,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Archive,
                        contentDescription = "Archive",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
                        modifier = Modifier
                            .size(14.dp)
                            .clickable(onClick = onArchiveClick)
                    )
                    if (chat.unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                    
                                .background(NothingRed)
                        )
                    }
                }
            }
        }
    }
}
}
@Composable
fun StartConversationDialog(
    onDismiss: () -> Unit,
    onChatCreated: (name: String, phone: String, photoUri: String?, email: String?, address: String?) -> Unit,
    deviceContacts: List<com.example.data.provider.DeviceContact>
) {
    var searchQuery by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }
    var isAddingNew by remember { mutableStateOf(false) }

    val filteredContacts = remember(searchQuery, deviceContacts) {
        if (searchQuery.isBlank()) deviceContacts
        else deviceContacts.filter {
            it.name.contains(searchQuery, ignoreCase = true) || 
            it.phoneNumber.contains(searchQuery)
        }
    }

    val isPhoneNumber = searchQuery.matches(Regex("^[+]?[0-9]{5,15}$"))
    val canCreateNew = isPhoneNumber && filteredContacts.none { it.phoneNumber.replace(Regex("\\D"), "") == searchQuery.replace(Regex("\\D"), "") }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .border(1.5.dp, MaterialTheme.colorScheme.onBackground, RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxSize()
            ) {
                NothingDotMatrixText(
                    text = "New chat",
                    dotSize = 1.5.dp,
                    charSpacing = 1.5.dp,
                    activeColor = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (isAddingNew) {
                    Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        Text("Add new contact", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onBackground.copy(0.5f))
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = { Text("Phone Number") }, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(value = newEmail, onValueChange = { newEmail = it }, label = { Text("Email (Optional)") }, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(value = newAddress, onValueChange = { newAddress = it }, label = { Text("Address (Optional)") }, modifier = Modifier.fillMaxWidth())
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Button(
                            onClick = { onChatCreated(newName.ifBlank { searchQuery }, searchQuery, null, newEmail, newAddress) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onBackground)
                        ) {
                            Text("START CHAT", color = MaterialTheme.colorScheme.background)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search or enter number", fontSize = 14.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier.weight(1f)
                    ) {
                        if (canCreateNew) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { isAddingNew = true }
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.size(40.dp).background(NothingRed, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.White)
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column {
                                        Text("New Conversation", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text(searchQuery, color = MaterialTheme.colorScheme.secondary, fontSize = 13.sp)
                                    }
                                }
                            }
                        }

                        items(filteredContacts.size) { index ->
                            val contact = filteredContacts[index]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onChatCreated(contact.name, contact.phoneNumber, contact.photoUri, contact.email, contact.address) }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (contact.photoUri != null) Color.Transparent else MaterialTheme.colorScheme.onBackground.copy(0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (contact.photoUri != null) {
                                        AsyncImage(
                                            model = contact.photoUri,
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                    } else {
                                        Text(contact.name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                                    }
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(contact.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(contact.phoneNumber, color = MaterialTheme.colorScheme.secondary, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = if (isAddingNew) { { isAddingNew = false } } else onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.onBackground, RoundedCornerShape(20.dp)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(if (isAddingNew) "BACK" else "CANCEL", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}
