package com.example.sms

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.data.database.AppDatabase
import com.example.data.model.ChatEntity
import com.example.data.model.MessageEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

class SmsReceiver : BroadcastReceiver() {
    
    companion object {
        const val CHANNEL_ID = "2fa_code_channel"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_DELIVER_ACTION || intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            val db = AppDatabase.getDatabase(context)
            val scope = CoroutineScope(Dispatchers.IO)
            
            for (sms in messages) {
                val sender = sms.originatingAddress ?: "Unknown"
                val body = sms.messageBody ?: ""
                val timestamp = sms.timestampMillis
                
                Log.d("SmsReceiver", "Incoming SMS from $sender: $body")
                
                scope.launch {
                    var chat = db.chatDao().getChatByPhone(sender)
                    if (chat == null) {
                        chat = ChatEntity(
                            id = UUID.randomUUID().toString(),
                            contactName = sender,
                            contactPhone = sender,
                            avatarColor = 0xFF424242.toInt(),
                            isPinned = false,
                            isArchived = false,
                            unreadCount = 1,
                            lastMessage = body,
                            lastMessageTime = timestamp
                        )
                        db.chatDao().insertChat(chat)
                    } else {
                        db.chatDao().updateLastMessage(chat.id, body, timestamp, chat.unreadCount + 1)
                    }
                    
                    val displayName = chat.contactName

                    // Show notifications using the chat display name
                    showGeneralNotification(context, displayName, body)

                    // Check for 2FA code
                    val code = extractCode(body)
                    if (code != null) {
                        showCodeNotification(context, code, displayName)
                    }

                    var parsedAttachmentPath: String? = null
                    var parsedAttachmentType = "NONE"
                    
                    val imgbbRegex = """https?://(?:i\.)?ibb\.co/\S+""".toRegex()
                    val ucareRegex = """https?://(ucarecdn\.com|4qr310b12x\.ucarecd\.net)/\S+""".toRegex()
                    
                    val imgbbMatch = imgbbRegex.find(body)
                    val ucareMatch = ucareRegex.find(body)
                    
                    if (imgbbMatch != null) {
                        parsedAttachmentPath = imgbbMatch.value
                        parsedAttachmentType = "IMAGE"
                    } else if (ucareMatch != null) {
                        parsedAttachmentPath = ucareMatch.value
                        parsedAttachmentType = "VOICE" 
                    }

                    val messageEntity = MessageEntity(
                        id = UUID.randomUUID().toString(),
                        chatId = chat.id,
                        senderId = "contact",
                        text = body,
                        timestamp = timestamp,
                        attachmentPath = parsedAttachmentPath,
                        attachmentType = parsedAttachmentType
                    )
                    db.messageDao().insertMessage(messageEntity)
                }
            }
        }
    }

    private fun extractCode(message: String): String? {
        val keywords = listOf("code", "authentication", "2factor")
        if (keywords.none { message.contains(it, ignoreCase = true) }) return null
        
        val regex = "\\b\\d{6,8}\\b".toRegex()
        val matchResult = regex.find(message)
        return matchResult?.value
    }

    private fun showCodeNotification(context: Context, code: String, sender: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "2FA Codes", NotificationManager.IMPORTANCE_HIGH)
            notificationManager.createNotificationChannel(channel)
        }
        
        val copyIntent = Intent(context, CopyCodeReceiver::class.java).apply {
            putExtra("code", code)
        }
        val copyPendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            copyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("New Authentication Code")
            .setContentText("Code from $sender: $code")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(android.R.drawable.ic_menu_edit, "Copy Code", copyPendingIntent)
            .setAutoCancel(true)
            
        notificationManager.notify(code.hashCode(), builder.build())
    }

    private fun showGeneralNotification(context: Context, sender: String, body: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("general_messages", "Messages", NotificationManager.IMPORTANCE_DEFAULT)
            notificationManager.createNotificationChannel(channel)
        }
        
        val builder = NotificationCompat.Builder(context, "general_messages")
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("New Message from $sender")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            
        notificationManager.notify(sender.hashCode(), builder.build())
    }
}

class CopyCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = intent.getStringExtra("code")
        if (code != null) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("2FA Code", code)
            clipboard.setPrimaryClip(clip)
            
            // Dismiss notification
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(code.hashCode())
        }
    }
}
