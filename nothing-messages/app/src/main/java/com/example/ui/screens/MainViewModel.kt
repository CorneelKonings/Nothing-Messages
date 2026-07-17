package com.example.ui.screens

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Log
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Telephony
import android.telephony.SmsManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChatEntity
import com.example.data.model.MessageEntity
import com.example.data.model.PresetEntity
import com.example.data.model.NoteEntity
import com.example.data.repository.MessageRepository
import com.example.data.provider.ContactsProvider
import com.example.data.provider.DeviceContact
import com.example.data.service.GeminiService
import com.example.sms.MmsSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ActiveNotification(
    val messageId: String,
    val chatId: String,
    val contactName: String,
    val messageText: String,
    val timestamp: Long
)

fun isDefaultSmsApp(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roleManager = context.getSystemService(RoleManager::class.java)
        roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
    } else {
        val defaultSmsPackage = Telephony.Sms.getDefaultSmsPackage(context)
        defaultSmsPackage == context.packageName
    }
}

sealed interface Screen {
    object Intro : Screen
    object Login : Screen
    object Onboarding : Screen
    object ConversationList : Screen
    data class ChatDetail(val chatId: String) : Screen
    object Settings : Screen
    object CustomPresets : Screen
    object EssentialNotes : Screen
}

class MainViewModel(private val context: Context) : ViewModel() {
    private val repository = MessageRepository(context)
    private val contactsProvider = ContactsProvider(context)
    private val googleContactsSyncManager = com.example.data.service.GoogleContactsSyncManager(context)
    
    private val _deviceContacts = MutableStateFlow<List<DeviceContact>>(emptyList())
    val deviceContacts: StateFlow<List<DeviceContact>> = _deviceContacts.asStateFlow()

    fun loadContacts() {
        viewModelScope.launch {
            try {
                val contacts = contactsProvider.getDeviceContacts()
                _deviceContacts.value = contacts
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    // SharedPreferences for settings & API key
    private val prefs: SharedPreferences = context.getSharedPreferences("nothing_messages_prefs", Context.MODE_PRIVATE)

    // UI Screen State
    var currentScreen by mutableStateOf<Screen>(
        if ((FirebaseAuth.getInstance().currentUser != null || prefs.getBoolean("is_guest_mode", false)) && prefs.getBoolean("onboarding_completed", false)) {
            Screen.ConversationList
        } else {
            Screen.Intro
        }
    )
        private set

    var isOnboardingCompleted by mutableStateOf(prefs.getBoolean("onboarding_completed", false))
        private set

    fun completeOnboarding() {
        isOnboardingCompleted = true
        prefs.edit().putBoolean("onboarding_completed", true).apply()
        importSystemMessages()
        navigateTo(Screen.ConversationList)
    }

    // Firebase Auth State
    var currentUser by mutableStateOf<FirebaseUser?>(FirebaseAuth.getInstance().currentUser)
        private set

    var isGuestMode by mutableStateOf(prefs.getBoolean("is_guest_mode", false))
        private set

    fun enterGuestMode(enabled: Boolean) {
        isGuestMode = enabled
        prefs.edit().putBoolean("is_guest_mode", enabled).apply()
        if (enabled) {
            if (!isOnboardingCompleted) {
                navigateTo(Screen.Onboarding)
            } else {
                navigateTo(Screen.ConversationList)
            }
        }
    }

    fun onUserLoggedIn(user: FirebaseUser) {
        currentUser = user
        isGuestMode = false
        prefs.edit().putBoolean("is_guest_mode", false).apply()
        
        // Sync Google profile details into database
        viewModelScope.launch(Dispatchers.IO) {
            val displayName = user.displayName ?: "Me"
            val emailAddress = user.email ?: ""
            val photoUrl = user.photoUrl?.toString()
            
            val profile = repository.allChats.first().find { it.isMe }
            val updatedProfile = if (profile != null) {
                profile.copy(
                    contactName = displayName,
                    email = emailAddress,
                    contactPhotoUri = photoUrl ?: profile.contactPhotoUri
                )
            } else {
                ChatEntity(
                    id = "me_contact",
                    contactName = displayName,
                    contactPhone = "",
                    avatarColor = 0xFF000000.toInt(),
                    isMe = true,
                    email = emailAddress,
                    contactPhotoUri = photoUrl
                )
            }
            repository.insertChatSync(updatedProfile)
            withContext(Dispatchers.Main) {
                _myProfile.value = updatedProfile
            }
        }

        if (!isOnboardingCompleted) {
            navigateTo(Screen.Onboarding)
        } else {
            navigateTo(Screen.ConversationList)
        }
    }

    fun syncGoogleContacts(accessToken: String) {
        viewModelScope.launch {
            googleContactsSyncManager.syncContacts(accessToken)
        }
    }

    fun logout() {
        FirebaseAuth.getInstance().signOut()
        currentUser = null
        isGuestMode = false
        prefs.edit().putBoolean("is_guest_mode", false).apply()
        navigateTo(Screen.Login)
    }

    // Notification Quick Reply State
    var activeNotification by mutableStateOf<ActiveNotification?>(null)

    // Onboarding Default SMS State
    var showOnboarding by mutableStateOf(false)
    var isDefaultSms by mutableStateOf(false)
        private set

    // Chats Flow
    val chats: StateFlow<List<ChatEntity>> = repository.allChats
        .onEach { list ->
            // Update shortcuts for top chats
            viewModelScope.launch {
                list.take(5).forEach { chat ->
                    publishChatShortcut(chat)
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val notes: StateFlow<List<NoteEntity>> = repository.allNotes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    var isAnalyzingNote by androidx.compose.runtime.mutableStateOf(false)
        private set

    fun createNote(text: String) {
        if (text.isBlank()) return
        isAnalyzingNote = true
        viewModelScope.launch {
            try {
                val currentApiKey = if (useBackendProxy) "" else getApiKeyToUse()
                val jsonResult = com.example.data.service.GeminiService.analyzeNote(
                    apiKey = currentApiKey,
                    noteText = text,
                    useProxy = useBackendProxy
                )
                
                val json = org.json.JSONObject(jsonResult)
                val category = json.optString("category", "Notes")
                val refinedText = json.optString("text", text)
                val targetTime = if (json.isNull("targetTime")) null else json.optString("targetTime", null)
                val explanation = json.optString("explanation", "Saved note.")
                
                val noteId = java.util.UUID.randomUUID().toString()
                val newNote = NoteEntity(
                    id = noteId,
                    text = refinedText,
                    dateCreated = System.currentTimeMillis(),
                    dateModified = System.currentTimeMillis(),
                    category = category,
                    aiDetectedActions = jsonResult,
                    reminderStatus = if (category == "Reminders" || category == "Alarms" || category == "Calendar") "PENDING" else "NONE"
                )
                repository.insertNote(newNote)

                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val chatMessage = hashMapOf(
                        "sender" to (_myProfile.value?.contactName ?: "user123"),
                        "text" to refinedText,
                        "timestamp" to System.currentTimeMillis(),
                        "category" to category
                    )
                    db.collection("notes")
                        .add(chatMessage)
                        .addOnSuccessListener { documentReference ->
                            println("Message sent with ID: ${documentReference.id}")
                        }
                } catch (e: Exception) {
                    Log.e("Firestore", "Failed to sync note", e)
                }

                // Update "Essential Notes" contact's last message to show this note!
                val notesChat = repository.getChatById("essential_notes")
                if (notesChat != null) {
                    repository.updateChat(notesChat.copy(
                        lastMessage = refinedText.take(60),
                        lastMessageTime = System.currentTimeMillis()
                    ))
                }

                if (category == "Reminders" || category == "Alarms" || category == "Calendar") {
                    viewModelScope.launch {
                        kotlinx.coroutines.delay(8000) // 8 seconds delay for demo notification
                        triggerLocalNotification("Essential notes ($category)", refinedText)
                    }
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error creating note", e)
                val newNote = NoteEntity(
                    id = java.util.UUID.randomUUID().toString(),
                    text = text,
                    dateCreated = System.currentTimeMillis(),
                    dateModified = System.currentTimeMillis(),
                    category = "Notes",
                    aiDetectedActions = null,
                    reminderStatus = "NONE"
                )
                repository.insertNote(newNote)
            } finally {
                isAnalyzingNote = false
            }
        }
    }

    fun createPlainNote(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            try {
                val noteId = java.util.UUID.randomUUID().toString()
                val newNote = NoteEntity(
                    id = noteId,
                    text = text,
                    dateCreated = System.currentTimeMillis(),
                    dateModified = System.currentTimeMillis(),
                    category = "Notes",
                    aiDetectedActions = null,
                    reminderStatus = "NONE"
                )
                repository.insertNote(newNote)

                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val chatMessage = hashMapOf(
                        "sender" to (_myProfile.value?.contactName ?: "user123"),
                        "text" to text,
                        "timestamp" to System.currentTimeMillis(),
                        "category" to "Notes"
                    )
                    db.collection("notes")
                        .add(chatMessage)
                        .addOnSuccessListener { documentReference ->
                            println("Message sent with ID: ${documentReference.id}")
                        }
                } catch (e: Exception) {
                    Log.e("Firestore", "Failed to sync note", e)
                }

                val notesChat = repository.getChatById("essential_notes")
                if (notesChat != null) {
                    repository.updateChat(notesChat.copy(
                        lastMessage = text.take(60),
                        lastMessageTime = System.currentTimeMillis()
                    ))
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error creating plain note", e)
            }
        }
    }

    fun analyzeExistingNote(note: NoteEntity) {
        isAnalyzingNote = true
        viewModelScope.launch {
            try {
                val currentApiKey = if (useBackendProxy) "" else getApiKeyToUse()
                val jsonResult = com.example.data.service.GeminiService.analyzeNote(
                    apiKey = currentApiKey,
                    noteText = note.text,
                    useProxy = useBackendProxy
                )
                
                val json = org.json.JSONObject(jsonResult)
                val category = json.optString("category", "Notes")
                val refinedText = json.optString("text", note.text)
                val targetTime = if (json.isNull("targetTime")) null else json.optString("targetTime", null)
                
                val updatedNote = note.copy(
                    text = refinedText,
                    dateModified = System.currentTimeMillis(),
                    category = category,
                    aiDetectedActions = jsonResult,
                    reminderStatus = if (category == "Reminders" || category == "Alarms" || category == "Calendar") "PENDING" else "NONE"
                )
                repository.updateNote(updatedNote)

                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val chatMessage = hashMapOf(
                        "sender" to (_myProfile.value?.contactName ?: "user123"),
                        "text" to refinedText,
                        "timestamp" to System.currentTimeMillis(),
                        "category" to category,
                        "completed" to (updatedNote.reminderStatus == "COMPLETED")
                    )
                    db.collection("notes")
                        .add(chatMessage)
                        .addOnSuccessListener { documentReference ->
                            println("Message sent with ID: ${documentReference.id}")
                        }
                } catch (e: Exception) {
                    Log.e("Firestore", "Failed to sync note", e)
                }

                val notesChat = repository.getChatById("essential_notes")
                if (notesChat != null) {
                    repository.updateChat(notesChat.copy(
                        lastMessage = refinedText.take(60),
                        lastMessageTime = System.currentTimeMillis()
                    ))
                }

                if (category == "Reminders" || category == "Alarms" || category == "Calendar") {
                    viewModelScope.launch {
                        kotlinx.coroutines.delay(3000)
                        triggerLocalNotification("Essential notes ($category)", refinedText)
                    }
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error analyzing existing note", e)
            } finally {
                isAnalyzingNote = false
            }
        }
    }

    fun updateNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.updateNote(note)
            
            try {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                val chatMessage = hashMapOf(
                    "sender" to (_myProfile.value?.contactName ?: "user123"),
                    "text" to note.text,
                    "timestamp" to System.currentTimeMillis(),
                    "category" to note.category,
                    "completed" to (note.reminderStatus == "COMPLETED")
                )
                db.collection("notes")
                    .add(chatMessage)
                    .addOnSuccessListener { documentReference ->
                        println("Message sent with ID: ${documentReference.id}")
                    }
            } catch (e: Exception) {
                Log.e("Firestore", "Failed to sync note", e)
            }

            // If the note was marked completed or updated, let's update the conversation's last message
            val notesChat = repository.getChatById("essential_notes")
            if (notesChat != null) {
                repository.updateChat(notesChat.copy(
                    lastMessage = note.text.take(60),
                    lastMessageTime = System.currentTimeMillis()
                ))
            }
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.deleteNote(note)
        }
    }

    private fun triggerLocalNotification(title: String, body: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel("essential_notes", "Essential notes", android.app.NotificationManager.IMPORTANCE_HIGH)
            notificationManager.createNotificationChannel(channel)
        }
        val builder = androidx.core.app.NotificationCompat.Builder(context, "essential_notes")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        notificationManager.notify(title.hashCode(), builder.build())
    }

    private val _myProfile = MutableStateFlow<ChatEntity?>(null)
    val myProfile: StateFlow<ChatEntity?> = _myProfile.asStateFlow()

    fun loadMyProfile() {
        viewModelScope.launch(Dispatchers.IO) {
            val profile = repository.allChats.first().find { it.isMe }
            if (profile == null) {
                var ownName = "Me"
                var ownNumber = ""

                // Query ContactsContract.Profile
                try {
                    val cursor = context.contentResolver.query(
                        android.provider.ContactsContract.Profile.CONTENT_URI,
                        null, null, null, null
                    )
                    cursor?.use {
                        if (it.moveToFirst()) {
                            ownName = it.getString(it.getColumnIndexOrThrow(android.provider.ContactsContract.Profile.DISPLAY_NAME)) ?: "Me"
                        }
                    }
                } catch (e: Exception) {
                    Log.e("MainViewModel", "Error loading profile contact", e)
                }
                
                // Try to get own phone number if possible
                val telephonyManager = context.getSystemService(android.telephony.TelephonyManager::class.java)
                try {
                    if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_PHONE_STATE) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        ownNumber = telephonyManager.line1Number ?: ""
                    }
                } catch (e: Exception) {
                    Log.e("MainViewModel", "Error getting phone number", e)
                }

                val newProfile = ChatEntity(
                    id = "me_contact",
                    contactName = ownName,
                    contactPhone = ownNumber,
                    avatarColor = 0xFF000000.toInt(),
                    isMe = true,
                    email = "",
                    address = ""
                )
                repository.insertChatSync(newProfile)
                withContext(Dispatchers.Main) {
                    _myProfile.value = newProfile
                }
            } else {
                withContext(Dispatchers.Main) {
                    _myProfile.value = profile
                }
            }
        }
    }

    // Presets Flow
    val presets: StateFlow<List<PresetEntity>> = repository.allPresets
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Messages for selected chat
    private val _currentMessages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val currentMessages: StateFlow<List<MessageEntity>> = _currentMessages.asStateFlow()

    // Active Chat Contact
    var activeChat by mutableStateOf<ChatEntity?>(null)
        private set

    // Settings States
    var apiKey by mutableStateOf(prefs.getString("api_key", "") ?: "")
        private set

    var themeMode by mutableStateOf(prefs.getString("theme_mode", "Dark") ?: "Dark") // "Light", "Dark", "System"
        private set

    var globalPatternType by mutableStateOf(prefs.getString("global_pattern_type", "Nothing Dots") ?: "Nothing Dots")
        private set

    var notificationsEnabled by mutableStateOf(prefs.getBoolean("notifications_enabled", true))
        private set

    var essentialNotesEnabled by mutableStateOf(prefs.getBoolean("essential_notes_enabled", true))
        private set

    var isPulsingEnabled by mutableStateOf(prefs.getBoolean("is_pulsing_enabled", false))
        private set

    var experimentalFeaturesEnabled by mutableStateOf(true) // Always enabled as requested
        private set

    var isAiEnabled by mutableStateOf(prefs.getBoolean("is_ai_enabled", true))
        private set

    var isImportingMessages by mutableStateOf(false)
        private set

    var useBackendProxy by mutableStateOf(prefs.getBoolean("use_backend_proxy", false))
        private set

    var backendProxyUrl by mutableStateOf(prefs.getString("backend_proxy_url", "https://your-secure-backend-domain.com") ?: "https://your-secure-backend-domain.com")
        private set

    // Input States
    var messageText by mutableStateOf("")
    var searchTxt by mutableStateOf("")
    var activeTabFilter by mutableStateOf("All") // "All", "Pinned", "Archived"
    var backgroundScrollOffset by mutableStateOf(0f)

    // Message Interaction States
    var replyToMessage by mutableStateOf<MessageEntity?>(null)
    var selectedMessageForInfo by mutableStateOf<MessageEntity?>(null)

    // Voice Message Recording Simulation States
    var isRecording by mutableStateOf(false)
        private set
    var isRecordingPaused by mutableStateOf(false)
        private set
    var recordingDurationSec by mutableStateOf(0)
        private set
    var recordingWaveform = mutableStateOf<List<Float>>(emptyList())
        private set
    var hasRecordingPreview by mutableStateOf(false)
    var isPlayingPreview by mutableStateOf(false)
        private set
    var previewPlaybackProgress by mutableStateOf(0f)
        private set

    // Attachment Picker
    var attachmentPickerVisible by mutableStateOf(false)

    // Scheduled Message States
    var isSchedulingMode by mutableStateOf(false)
    var scheduledTimeMs by mutableStateOf(0L)

    // AI Rewriting states
    var isRewriting by mutableStateOf(false)
        private set
    var rewriteError by mutableStateOf<String?>(null)
        private set
    var rewriteSuccess by mutableStateOf(false)
        private set

    // Active typing simulator for Carl Pei
    var isContactTyping by mutableStateOf(false)
        private set

    init {
        com.example.data.service.NetworkClient.updateBaseUrl(backendProxyUrl)
        viewModelScope.launch {
            if (!prefs.getBoolean("demo_data_cleared", false)) {
                repository.clearAllMessages()
                prefs.edit().putBoolean("demo_data_cleared", true).apply()
            }
            
            // Ensure Essential Notes is always initialized in the database
            val existingNotes = repository.getChatById("essential_notes")
            if (existingNotes == null) {
                repository.insertChat(ChatEntity(
                    id = "essential_notes",
                    contactName = "Essential Notes",
                    contactPhone = "000",
                    avatarColor = 0xFFFFEC00.toInt(),
                    isPinned = true,
                    isArchived = false,
                    unreadCount = 0,
                    lastMessage = "Capture notes, tasks, ideas",
                    lastMessageTime = System.currentTimeMillis()
                ))
            }

            if (!prefs.getBoolean("presets_seeded_v2", false)) {
                val defaults = listOf(
                    com.example.data.model.PresetEntity(id = java.util.UUID.randomUUID().toString(), name = "Rewrite", iconName = "edit", prompt = "Rewrite this text to be clearer."),
                    com.example.data.model.PresetEntity(id = java.util.UUID.randomUUID().toString(), name = "Make More Formal", iconName = "work", prompt = "Rewrite this text to be more formal and professional."),
                    com.example.data.model.PresetEntity(id = java.util.UUID.randomUUID().toString(), name = "Make Friendlier", iconName = "chat", prompt = "Rewrite this text to be friendlier and warmer."),
                    com.example.data.model.PresetEntity(id = java.util.UUID.randomUUID().toString(), name = "Shorten", iconName = "edit", prompt = "Make this text much shorter and concise."),
                    com.example.data.model.PresetEntity(id = java.util.UUID.randomUUID().toString(), name = "Expand", iconName = "edit", prompt = "Expand this text with more details."),
                    com.example.data.model.PresetEntity(id = java.util.UUID.randomUUID().toString(), name = "Fix Grammar", iconName = "edit", prompt = "Fix any grammatical or spelling errors in this text."),
                    com.example.data.model.PresetEntity(id = java.util.UUID.randomUUID().toString(), name = "Translate", iconName = "chat", prompt = "Translate this text into English if it's not, or into Spanish if it is."),
                    com.example.data.model.PresetEntity(id = java.util.UUID.randomUUID().toString(), name = "Summarize", iconName = "star", prompt = "Provide a one line summary of this text."),
                    com.example.data.model.PresetEntity(id = java.util.UUID.randomUUID().toString(), name = "Change Tone", iconName = "star", prompt = "Rewrite this text to be confident and crisp."),
                    com.example.data.model.PresetEntity(id = java.util.UUID.randomUUID().toString(), name = "Continue Writing", iconName = "edit", prompt = "Continue writing this text naturally.")
                )
                defaults.forEach { repository.insertPreset(it) }
                prefs.edit().putBoolean("presets_seeded_v2", true).apply()
            }
            
            loadMyProfile()
            
            // Automatic one-time SMS import
            if (!prefs.getBoolean("sms_import_performed_v1", false)) {
                importSystemMessages()
                prefs.edit().putBoolean("sms_import_performed_v1", true).apply()
            }
        }
        startScheduledMessageDeliveryChecker()
        checkDefaultSmsStatus(context)
    }

    private var messageJob: kotlinx.coroutines.Job? = null

    fun navigateTo(screen: Screen) {
        currentScreen = screen
        messageJob?.cancel()
        
        if (screen is Screen.ChatDetail) {
            if (activeChat?.id != screen.chatId) {
                activeChat = null
            }
            _currentMessages.value = emptyList() // Clear immediately when switching
            messageText = "" // Clear input when switching
            messageJob = viewModelScope.launch {
                val chat = repository.getChatById(screen.chatId)
                if (chat != null) {
                    activeChat = chat
                }
                
                // Publish dynamic shortcut for sharing
                activeChat?.let { publishChatShortcut(it) }

                repository.clearUnread(screen.chatId)
                repository.getMessagesForChat(screen.chatId).collect {
                    _currentMessages.value = it
                }
            }
        } else {
            activeChat = null
            _currentMessages.value = emptyList()
            messageText = "" // Clear input when leaving chat
        }
    }

    private fun publishChatShortcut(chat: ChatEntity) {
        val shortcut = ShortcutInfoCompat.Builder(context, chat.id)
            .setShortLabel(chat.contactName)
            .setLongLabel(chat.contactName)
            .setIcon(IconCompat.createWithResource(context, com.example.R.mipmap.ic_launcher))
            .setIntent(Intent(context, com.example.MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra("chat_id", chat.id)
            })
            .setCategories(setOf("com.example.category.CHATS", "android.content.pm.shortcut.conversation"))
            .setPerson(
                androidx.core.app.Person.Builder()
                    .setName(chat.contactName)
                    .setKey(chat.id)
                    .build()
            )
            .setLongLived(true)
            .build()

        ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)
    }

    fun openContactInfo(phoneNumber: String) {
        viewModelScope.launch {
            val chat = repository.getChatByPhoneSync(phoneNumber)
            // If it's not in our database OR it's just a number (unsaved), call it
            if (chat != null && chat.contactName != chat.contactPhone) {
                selectedProfile = chat
                showProfileCard = true
            } else {
                // If not in contacts or just a number, call it as requested
                val intent = Intent(Intent.ACTION_DIAL)
                intent.data = android.net.Uri.parse("tel:$phoneNumber")
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(intent)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    var showProfileCard by mutableStateOf(false)
    var selectedProfile by mutableStateOf<ChatEntity?>(null)

    fun handleSharedContent(intent: Intent) {
        if (intent.action == Intent.ACTION_SEND || intent.action == Intent.ACTION_SEND_MULTIPLE) {
            // Check for Direct Share / Shortcut ID
            val shortcutId = intent.getStringExtra(Intent.EXTRA_SHORTCUT_ID)
            val chatIdFromExtra = intent.getStringExtra("chat_id")
            val targetChatId = shortcutId ?: chatIdFromExtra

            if (targetChatId != null) {
                navigateTo(Screen.ChatDetail(targetChatId))
            }

            val type = intent.type ?: return
            if (type.startsWith("text/")) {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let {
                    messageText = it
                }
                return
            }

            if (type.startsWith("image/") || type.startsWith("video/") || type.startsWith("application/")) {
                val streamUri = intent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
                    ?: intent.clipData?.getItemAt(0)?.uri
                    ?: return

                sharedMediaUri = streamUri
                sharedMediaType = when {
                    type.startsWith("image/") -> "IMAGE"
                    type.startsWith("video/") -> "VIDEO"
                    else -> "FILE"
                }
                showStartChatDialogFromShare = true
                if (currentScreen !is Screen.ConversationList) {
                    navigateTo(Screen.ConversationList)
                }
            }
        }
    }

    var showStartChatDialogFromShare by mutableStateOf(false)
    var sharedMediaUri by mutableStateOf<android.net.Uri?>(null)
    var sharedMediaType by mutableStateOf("NONE")
    var pendingCameraUri by mutableStateOf<android.net.Uri?>(null)

    fun createNewChat(name: String, phone: String, photoUri: String? = null, email: String? = null, address: String? = null): ChatEntity {
        val chatId = UUID.randomUUID().toString()
        val chat = ChatEntity(
            id = chatId,
            contactName = name,
            contactPhone = phone,
            avatarColor = 0xFF424242.toInt(),
            isPinned = false,
            isArchived = false,
            unreadCount = 0,
            lastMessage = "Conversation started",
            lastMessageTime = System.currentTimeMillis(),
            contactPhotoUri = photoUri,
            email = email,
            address = address
        )
        viewModelScope.launch {
            val existing = repository.getChatByPhoneSync(phone)
            if (existing != null) {
                activeChat = existing
                navigateTo(Screen.ChatDetail(existing.id))
            } else {
                repository.insertChat(chat)
                activeChat = chat
                navigateTo(Screen.ChatDetail(chatId))
            }
        }
        return chat
    }

    fun updateProfile(chat: ChatEntity) {
        viewModelScope.launch {
            repository.updateChat(chat)
            if (chat.isMe) {
                _myProfile.value = chat
            }
            if (selectedProfile?.id == chat.id) {
                selectedProfile = chat
            }
        }
    }

    private fun sendSmsInternal(recipientNumber: String, text: String, msgId: String) {
        val smsManager = context.getSystemService(SmsManager::class.java)
        val sentIntent = android.app.PendingIntent.getBroadcast(
            context, msgId.hashCode(),
            Intent(context, com.example.sms.SmsStatusReceiver::class.java).apply {
                action = "SMS_SENT"
                putExtra("message_id", msgId)
            },
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
        val deliveredIntent = android.app.PendingIntent.getBroadcast(
            context, msgId.hashCode(),
            Intent(context, com.example.sms.SmsStatusReceiver::class.java).apply {
                action = "SMS_DELIVERED"
                putExtra("message_id", msgId)
            },
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        val parts = smsManager.divideMessage(text)
        if (parts.size > 1) {
            val sentIntents = ArrayList<android.app.PendingIntent>()
            val deliveredIntents = ArrayList<android.app.PendingIntent>()
            for (i in parts.indices) {
                sentIntents.add(sentIntent)
                deliveredIntents.add(deliveredIntent)
            }
            smsManager.sendMultipartTextMessage(recipientNumber, null, parts, sentIntents, deliveredIntents)
        } else {
            smsManager.sendTextMessage(recipientNumber, null, text, sentIntent, deliveredIntent)
        }
        Log.d("Messaging", "SMS transaction initiated with native SmsManager: $msgId")
    }

    private fun resolveAttachmentPath(attachmentPath: String?, mimeType: String?): String? {
        if (attachmentPath.isNullOrBlank()) return null

        if (mimeType?.startsWith("image/") == true) {
            return try {
                when {
                    attachmentPath.startsWith("content://") || attachmentPath.startsWith("file://") -> {
                        val uri = Uri.parse(attachmentPath)
                        MmsSender.compressImageToFile(context, uri)?.absolutePath
                    }
                    attachmentPath.startsWith("/") -> {
                        MmsSender.compressImageFile(File(attachmentPath))?.absolutePath
                            ?: attachmentPath
                    }
                    else -> attachmentPath
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }

        if (attachmentPath.startsWith("content://") || attachmentPath.startsWith("file://")) {
            val uri = Uri.parse(attachmentPath)
            val extension = when {
                mimeType?.startsWith("video/") == true -> ".mp4"
                mimeType?.startsWith("audio/") == true -> ".m4a"
                else -> ".bin"
            }
            val targetFile = File(context.cacheDir, "attachment_${System.currentTimeMillis()}$extension")
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return null
            } catch (e: Exception) {
                e.printStackTrace()
                return null
            }
            return targetFile.absolutePath
        }
        return attachmentPath
    }


    // --- Message Actions ---
    fun sendMessage(text: String = messageText, attachmentType: String = "NONE", attachmentPath: String? = null, voiceDuration: Int = 0, targetChat: ChatEntity? = null) {
        val chat = targetChat ?: activeChat ?: return
        if (text.isBlank() && attachmentType == "NONE") return

        viewModelScope.launch {
            val resolvedAttachmentPath = if (attachmentType != "NONE") {
                resolveAttachmentPath(attachmentPath, when (attachmentType) {
                    "IMAGE", "GIF" -> "image/jpeg"
                    "VIDEO" -> "video/mp4"
                    "VOICE" -> "audio/aac"
                    else -> null
                })
            } else null

            val displayText = when {
                attachmentType == "IMAGE" || attachmentType == "GIF" -> "Check out this cool image!"
                attachmentType == "VIDEO" -> "Check out this cool video!"
                attachmentType == "VOICE" -> "Check out this cool voice note!"
                else -> text
            }

            if (isSchedulingMode && scheduledTimeMs > System.currentTimeMillis()) {
                // Save scheduled message
                val scheduledMsg = MessageEntity(
                    id = UUID.randomUUID().toString(),
                    chatId = chat.id,
                    senderId = "me",
                    text = displayText.ifBlank { text },
                    timestamp = System.currentTimeMillis(),
                    attachmentPath = resolvedAttachmentPath,
                    attachmentType = attachmentType,
                    voiceDurationSec = voiceDuration,
                    isScheduled = true,
                    scheduledTime = scheduledTimeMs,
                    replyToId = replyToMessage?.id,
                    replyToText = replyToMessage?.text
                )
                repository.insertMessage(scheduledMsg)
                // Toast or notify
                isSchedulingMode = false
                scheduledTimeMs = 0L
            } else {
                // Direct message
                val msgId = UUID.randomUUID().toString()
                val msg = MessageEntity(
                    id = msgId,
                    chatId = chat.id,
                    senderId = "me",
                    text = displayText.ifBlank { text },
                    timestamp = System.currentTimeMillis(),
                    attachmentPath = resolvedAttachmentPath,
                    attachmentType = attachmentType,
                    voiceDurationSec = voiceDuration,
                    replyToId = replyToMessage?.id,
                    replyToText = replyToMessage?.text,
                    status = "SENDING"
                )
                repository.insertMessage(msg)

                // Simulate realistic SENT -> DELIVERED receipts
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    kotlinx.coroutines.delay(600)
                    repository.updateMessageStatus(msgId, "SENT")
                    kotlinx.coroutines.delay(1200)
                    repository.updateMessageStatus(msgId, "DELIVERED")
                }

                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val chatMessage = hashMapOf(
                        "sender" to (_myProfile.value?.contactName ?: "me"),
                        "receiver" to chat.contactName,
                        "text" to (displayText.ifBlank { text }),
                        "timestamp" to System.currentTimeMillis()
                    )
                    db.collection("messages")
                        .add(chatMessage)
                        .addOnSuccessListener { documentReference ->
                            Log.d("Firestore", "Message sent with ID: ${documentReference.id}")
                        }
                        .addOnFailureListener { e ->
                            Log.e("Firestore", "Error adding document", e)
                        }
                } catch (e: Exception) {
                    Log.e("Firestore", "Failed to initialize or send to Firestore", e)
                }

                // Real SMS/MMS Sending using Transaction API
                try {
                    Log.d("Messaging", "Message send started: $msgId")
                    if (attachmentType != "NONE" && resolvedAttachmentPath != null) {
                        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            android.util.Log.d("Messaging", "Starting upload for attachment type: $attachmentType at path: $resolvedAttachmentPath")
                            val url = if (attachmentType == "IMAGE" || attachmentType == "GIF") {
                                com.example.sms.MediaUploader.uploadToImgbb(File(resolvedAttachmentPath))
                            } else {
                                com.example.sms.MediaUploader.uploadToUploadcare(File(resolvedAttachmentPath))
                            }
                            android.util.Log.d("Messaging", "Upload complete, URL: $url")
                            
                            // Cleanup temporary voice recordings from cache
                            if (attachmentType == "VOICE" && false && resolvedAttachmentPath.contains("cache/recording_")) {
                                try { File(resolvedAttachmentPath).delete() } catch (e: Exception) {}
                            }
                            
                            if (url != null) {
                                val msgToUpdate = repository.getMessageById(msgId)
                                if (msgToUpdate != null) {
                                    repository.updateMessage(msgToUpdate.copy(attachmentPath = url))
                                }
                                val textWithUrl = if (displayText.isNotBlank()) "$displayText $url" else url
                                android.util.Log.d("Messaging", "Sending SMS with URL appended: $textWithUrl")
                                sendSmsInternal(chat.contactPhone, textWithUrl, msgId)
                            } else {
                                android.util.Log.e("Messaging", "Upload failed for $attachmentType, marking message as FAILED")
                                repository.updateMessageStatus(msgId, "FAILED")
                            }
                        }
                    } else if (text.isNotBlank()) {
                        sendSmsInternal(chat.contactPhone, text, msgId)
                    }
                } catch (e: Exception) {
                    Log.e("Messaging", "Message send failed: $msgId", e)
                    repository.updateMessageStatus(msgId, "FAILED")
                }

                // Remove simulated contact reply as requested
                // simulateContactReply(chat.id, text)
            }

            messageText = ""
            replyToMessage = null
        }
    }


    fun deleteMessage(message: MessageEntity) {
        viewModelScope.launch {
            repository.deleteMessage(message)
        }
    }

    fun addReaction(message: MessageEntity, reaction: String) {
        viewModelScope.launch {
            val currentReactions = if (message.reactions.isBlank()) {
                reaction
            } else {
                val list = message.reactions.split(",").toMutableList()
                if (list.contains(reaction)) {
                    list.remove(reaction)
                } else {
                    list.add(reaction)
                }
                list.joinToString(",")
            }
            repository.updateMessage(message.copy(reactions = currentReactions))
        }
    }

    fun togglePinChat(chat: ChatEntity) {
        viewModelScope.launch {
            repository.updateChat(chat.copy(isPinned = !chat.isPinned))
        }
    }

    fun toggleArchiveChat(chat: ChatEntity) {
        viewModelScope.launch {
            repository.updateChat(chat.copy(isArchived = !chat.isArchived))
        }
    }

    // --- Voice Recording Logic (Production Ready) ---
    private var mediaRecorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recordingStartTime: Long = 0L
    private var recordingTimerJob: kotlinx.coroutines.Job? = null
    private var waveformJob: kotlinx.coroutines.Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var playbackTimerJob: kotlinx.coroutines.Job? = null
    var recordingOutputPath by mutableStateOf<String?>(null)
        private set

    fun startVoiceRecording() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return
        }

        try {
            val file = File(context.cacheDir, "recording_${System.currentTimeMillis()}.m4a")
            recordingFile = file
            recordingOutputPath = file.absolutePath
            
            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            
            isRecording = true
            isRecordingPaused = false
            hasRecordingPreview = false
            recordingDurationSec = 0
            recordingStartTime = SystemClock.elapsedRealtime()
            recordingWaveform.value = emptyList()
            
            startRecordingTimer()
            startWaveformPolling()
        } catch (e: Exception) {
            e.printStackTrace()
            isRecording = false
        }
    }

    private fun startRecordingTimer() {
        recordingTimerJob?.cancel()
        recordingTimerJob = viewModelScope.launch {
            while (isRecording && !isRecordingPaused) {
                delay(200)
                recordingDurationSec = ((SystemClock.elapsedRealtime() - recordingStartTime) / 1000).toInt()
            }
        }
    }

    private fun startWaveformPolling() {
        waveformJob?.cancel()
        waveformJob = viewModelScope.launch(Dispatchers.IO) {
            while (isRecording && !isRecordingPaused) {
                val maxAmp = try {
                    mediaRecorder?.maxAmplitude ?: 0
                } catch (_: Exception) {
                    0
                }
                val normalized = (maxAmp / 32767f).coerceIn(0.05f, 1f)
                val smoothed = (normalized * 0.6f) + (recordingWaveform.value.lastOrNull() ?: normalized) * 0.4f
                launch(Dispatchers.Main) {
                    recordingWaveform.value = (recordingWaveform.value + smoothed.coerceIn(0f, 1f)).takeLast(96)
                }
                delay(80)
            }
        }
    }

    fun pauseVoiceRecording() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                mediaRecorder?.pause()
                isRecordingPaused = true
                recordingTimerJob?.cancel()
                waveformJob?.cancel()
            } catch (_: Exception) {}
        }
    }

    fun resumeVoiceRecording() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                mediaRecorder?.resume()
                isRecordingPaused = false
                recordingStartTime = SystemClock.elapsedRealtime() - (recordingDurationSec * 1000L)
                startRecordingTimer()
                startWaveformPolling()
            } catch (_: Exception) {}
        }
    }

    fun stopVoiceRecording() {
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
            mediaRecorder = null
            isRecording = false
            isRecordingPaused = false
            hasRecordingPreview = true
            recordingTimerJob?.cancel()
            waveformJob?.cancel()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun deleteRecording(deleteFile: Boolean = true) {
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        } catch (_: Exception) {}
        mediaRecorder = null
        if (deleteFile) {
            recordingFile?.delete()
        }
        recordingFile = null
        recordingOutputPath = null
        hasRecordingPreview = false
        recordingDurationSec = 0
        recordingWaveform.value = emptyList()
        isPlayingPreview = false
        previewPlaybackProgress = 0f
        recordingTimerJob?.cancel()
        waveformJob?.cancel()
        playbackTimerJob?.cancel()
        mediaPlayer?.release()
        mediaPlayer = null
    }

    fun playVoicePreview() {
        val filePath = recordingOutputPath ?: return
        if (!hasRecordingPreview) return

        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            try {
                setDataSource(filePath)
                prepare()
                start()
                isPlayingPreview = true
                playbackTimerJob?.cancel()
                playbackTimerJob = viewModelScope.launch {
                    while (isPlayingPreview && mediaPlayer != null) {
                        val duration = mediaPlayer?.duration?.takeIf { it > 0 } ?: recordingDurationSec * 1000
                        val position = mediaPlayer?.currentPosition ?: 0
                        previewPlaybackProgress = if (duration > 0) position.toFloat() / duration else 0f
                        if (position >= duration) {
                            isPlayingPreview = false
                            previewPlaybackProgress = 1f
                            break
                        }
                        delay(100)
                    }
                    if (!isPlayingPreview) {
                        mediaPlayer?.release()
                        mediaPlayer = null
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                isPlayingPreview = false
            }
        }
    }

    fun pauseVoicePreview() {
        isPlayingPreview = false
        mediaPlayer?.pause()
        playbackTimerJob?.cancel()
    }

    fun scrubVoicePreview(progress: Float) {
        previewPlaybackProgress = progress.coerceIn(0f, 1f)
        val duration = mediaPlayer?.duration?.takeIf { it > 0 } ?: recordingDurationSec * 1000
        val seekPosition = (duration * previewPlaybackProgress).toInt()
        mediaPlayer?.seekTo(seekPosition)
        if (isPlayingPreview) {
            playVoicePreview()
        }
    }

    fun sendVoiceMessage() {
        if (!hasRecordingPreview) return
        sendMessage(
            text = "Voice message (${recordingDurationSec}s)",
            attachmentType = "VOICE",
            attachmentPath = recordingOutputPath,
            voiceDuration = recordingDurationSec
        )
        deleteRecording(deleteFile = false)
    }

    private fun isKeyPlaceholder(key: String): Boolean {
        val trimmed = key.trim()
        return trimmed.isBlank() || 
               trimmed == "MY_GEMINI_API_KEY" || 
               trimmed == "AIzaSyCpf70MLJ0d_zlBQzUt7Xz8EkVvY4Y50Kg" ||
               trimmed.startsWith("AIzaSyCpf70MLJ0d")
    }

    private fun getApiKeyToUse(): String {
        if (apiKey.isNotBlank() && !isKeyPlaceholder(apiKey)) {
            return apiKey.trim()
        }
        val buildConfigKey = com.example.BuildConfig.GEMINI_API_KEY
        if (buildConfigKey.isNotBlank() && !isKeyPlaceholder(buildConfigKey)) {
            return buildConfigKey.trim()
        }
        return ""
    }

    // --- AI Essential Compose Assistant ---
    var activeComposeAction by mutableStateOf<String?>(null)
        private set

    fun runNothingCompose(action: String, customPrompt: String? = null) {
        if (messageText.isBlank()) return
        activeComposeAction = action
        isRewriting = true
        rewriteError = null

        viewModelScope.launch {
            val keyToUse = if (useBackendProxy) "" else getApiKeyToUse()
            
            if (!useBackendProxy && keyToUse.isBlank()) {
                isRewriting = false
                rewriteError = "Google AI Studio API Key is not set. Please add it in Settings."
                return@launch
            }

            val result = GeminiService.rewrite(
                apiKey = keyToUse,
                action = action,
                text = messageText,
                customPrompt = customPrompt,
                useProxy = useBackendProxy
            )

            if (result.startsWith("Error:")) {
                rewriteError = result
                isRewriting = false
            } else {
                rewriteSuccess = true
                messageText = result
                delay(2000)
                rewriteSuccess = false
                isRewriting = false
            }
        }
    }

    // --- Settings Storage ---
    fun saveApiKey(newKey: String) {
        val trimmed = newKey.trim()
        apiKey = trimmed
        prefs.edit().putString("api_key", trimmed).apply()
    }

    fun updateThemeMode(newTheme: String) {
        themeMode = newTheme
        prefs.edit().putString("theme_mode", newTheme).apply()
    }

    fun updateGlobalPatternType(type: String) {
        globalPatternType = type
        prefs.edit().putString("global_pattern_type", type).apply()
    }

    fun toggleNotifications(enabled: Boolean) {
        notificationsEnabled = enabled
        prefs.edit().putBoolean("notifications_enabled", enabled).apply()
    }

    fun toggleEssentialNotes(enabled: Boolean) {
        essentialNotesEnabled = enabled
        prefs.edit().putBoolean("essential_notes_enabled", enabled).apply()
    }

    fun togglePulsing(enabled: Boolean) {
        isPulsingEnabled = enabled
        prefs.edit().putBoolean("is_pulsing_enabled", enabled).apply()
    }

    fun toggleExperimentalFeatures(enabled: Boolean) {
        experimentalFeaturesEnabled = enabled
        prefs.edit().putBoolean("experimental_features", enabled).apply()
    }

    fun toggleAi(enabled: Boolean) {
        isAiEnabled = enabled
        prefs.edit().putBoolean("is_ai_enabled", enabled).apply()
    }

    fun sendFeedback(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            try {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                val feedback = hashMapOf(
                    "userId" to (currentUser?.uid ?: "guest"),
                    "email" to (currentUser?.email ?: "guest"),
                    "text" to text,
                    "timestamp" to System.currentTimeMillis(),
                    "device" to Build.MODEL,
                    "version" to "1.0.1"
                )
                db.collection("feedback")
                    .add(feedback)
                    .addOnSuccessListener {
                        Log.d("Feedback", "Feedback sent successfully")
                    }
                    .addOnFailureListener { e ->
                        Log.e("Feedback", "Error sending feedback", e)
                    }
            } catch (e: Exception) {
                Log.e("Feedback", "Firestore not available", e)
            }
        }
    }

    fun toggleUseBackendProxy(enabled: Boolean) {
        useBackendProxy = enabled
        prefs.edit().putBoolean("use_backend_proxy", enabled).apply()
    }

    fun updateBackendProxyUrl(url: String) {
        val trimmed = url.trim()
        backendProxyUrl = trimmed
        prefs.edit().putString("backend_proxy_url", trimmed).apply()
        com.example.data.service.NetworkClient.updateBaseUrl(trimmed)
    }

    // --- Custom Presets Management ---
    fun createPreset(name: String, icon: String, prompt: String) {
        if (name.isBlank() || prompt.isBlank()) return
        viewModelScope.launch {
            val preset = PresetEntity(
                id = UUID.randomUUID().toString(),
                name = name,
                iconName = icon,
                prompt = prompt
            )
            repository.insertPreset(preset)
        }
    }

    fun deletePreset(preset: PresetEntity) {
        viewModelScope.launch {
            repository.deletePreset(preset)
        }
    }

    fun updatePreset(preset: PresetEntity) {
        viewModelScope.launch {
            repository.insertPreset(preset)
        }
    }

    // --- Scheduled Messages Delivery Loop ---
    private fun startScheduledMessageDeliveryChecker() {
        viewModelScope.launch {
            while (true) {
                delay(2000) // check every 2 seconds
                val now = System.currentTimeMillis()
                val schedList = repository.scheduledMessages.first()
                for (msg in schedList) {
                    if (msg.scheduledTime <= now) {
                        repository.deliverScheduledMessage(msg.id, now)
                        // Trigger immediate notification if needed (messageJob handles UI update automatically)
                    }
                }
            }
        }
    }

    fun replyToNotification(chatId: String, replyText: String) {
        if (replyText.isBlank()) return
        viewModelScope.launch {
            val chat = repository.getChatById(chatId)
            if (chat != null) {
                sendMessage(text = replyText, attachmentType = "NONE", attachmentPath = null, voiceDuration = 0, targetChat = chat)
            }
            activeNotification = null
        }
    }

    fun updateChatCustomization(chatId: String, colorHex: String?, patternType: String?) {
        viewModelScope.launch {
            val chat = repository.getChatById(chatId) ?: return@launch
            val updatedChat = chat.copy(customBgColorHex = colorHex, customPatternType = patternType)
            repository.updateChat(updatedChat)
            
            // update activeChat state if currently opened
            if (activeChat?.id == chatId) {
                activeChat = updatedChat
            }
        }
    }

    fun checkDefaultSmsStatus(context: Context) {
        isDefaultSms = isDefaultSmsApp(context)
        showOnboarding = !isDefaultSms
    }

    fun completeOnboarding(context: Context) {
        isDefaultSms = isDefaultSmsApp(context)
        if (!isDefaultSms) {
            showOnboarding = true
            return
        }
        showOnboarding = false
        prefs.edit().putBoolean("onboarding_done", true).apply()
        // Start initial import when onboarding is completed
        importSystemMessages()
    }

    fun importSystemMessages() {
        if (isImportingMessages) return
        isImportingMessages = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cursor = context.contentResolver.query(
                    Telephony.Sms.CONTENT_URI,
                    arrayOf(
                        Telephony.Sms.ADDRESS,
                        Telephony.Sms.BODY,
                        Telephony.Sms.DATE,
                        Telephony.Sms.TYPE
                    ),
                    null,
                    null,
                    Telephony.Sms.DATE + " ASC"
                )

                val chatCache = mutableMapOf<String, ChatEntity>()
                val messageCache = mutableMapOf<String, Set<String>>() // chatId to set of message keys

                cursor?.use {
                    val addressIndex = it.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIndex = it.getColumnIndex(Telephony.Sms.BODY)
                    val dateIndex = it.getColumnIndex(Telephony.Sms.DATE)
                    val typeIndex = it.getColumnIndex(Telephony.Sms.TYPE)

                    while (it.moveToNext()) {
                        val address = it.getString(addressIndex) ?: "Unknown"
                        val body = it.getString(bodyIndex) ?: ""
                        val timestamp = it.getLong(dateIndex)
                        val type = it.getInt(typeIndex) // 1 = inbox, 2 = sent

                        // Find or create chat
                        var chat = chatCache[address] ?: repository.getChatByPhoneSync(address)
                        if (chat == null) {
                            val chatId = UUID.randomUUID().toString()
                            chat = ChatEntity(
                                id = chatId,
                                contactName = address,
                                contactPhone = address,
                                avatarColor = 0xFF424242.toInt(),
                                isPinned = false,
                                isArchived = false,
                                unreadCount = 0,
                                lastMessage = body,
                                lastMessageTime = timestamp
                            )
                            repository.insertChatSync(chat)
                            chatCache[address] = chat
                        } else {
                            if (timestamp > chat.lastMessageTime) {
                                repository.updateLastMessageSync(chat.id, body, timestamp, chat.unreadCount)
                                chatCache[address] = chat.copy(lastMessage = body, lastMessageTime = timestamp)
                            }
                        }

                        // Get message cache for this chat
                        val existingKeys = messageCache.getOrPut(chat.id) {
                            repository.getMessagesForChat(chat!!.id).first().map { msg ->
                                "${msg.text}_${msg.timestamp}_${msg.senderId}"
                            }.toSet()
                        }

                        val currentKey = "${body}_${timestamp}_${if (type == 1) "contact" else "me"}"
                        if (!existingKeys.contains(currentKey)) {
                            val messageId = UUID.randomUUID().toString()
                            val messageEntity = MessageEntity(
                                id = messageId,
                                chatId = chat.id,
                                senderId = if (type == 1) "contact" else "me",
                                text = body,
                                timestamp = timestamp
                            )
                            repository.insertMessageSync(messageEntity)
                            // Update cache for next iteration in same chat
                            messageCache[chat.id] = existingKeys + currentKey
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("Import", "Error importing messages", e)
            } finally {
                withContext(Dispatchers.Main) {
                    isImportingMessages = false
                }
            }
        }
    }
}

class MainViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
