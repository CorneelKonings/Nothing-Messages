package com.example.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.database.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val messageId = intent.getStringExtra("message_id") ?: return
        val action = intent.action
        Log.d("Messaging", "SMS status receiver triggered: $action for message: $messageId")
        
        val database = AppDatabase.getDatabase(context)
        val messageDao = database.messageDao()
        
        CoroutineScope(Dispatchers.IO).launch {
            when (action) {
                "SMS_SENT" -> {
                    val resultCode = resultCode
                    if (resultCode == android.app.Activity.RESULT_OK) {
                        Log.d("Messaging", "SMS sent successfully: $messageId")
                        messageDao.updateMessageStatus(messageId, "SENT")
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            android.widget.Toast.makeText(context, "Verzonden naar provider", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Log.e("Messaging", "SMS send failed: $messageId, resultCode: $resultCode")
                        messageDao.updateMessageStatus(messageId, "FAILED")
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            android.widget.Toast.makeText(context, "Verzenden mislukt", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                "SMS_DELIVERED" -> {
                    if (resultCode == android.app.Activity.RESULT_OK) {
                        Log.d("Messaging", "SMS delivered: $messageId")
                        messageDao.updateMessageStatus(messageId, "DELIVERED")
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            android.widget.Toast.makeText(context, "Afgeleverd op toestel", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Log.w("Messaging", "SMS delivery report failure for: $messageId, resultCode: $resultCode")
                    }
                }
            }
        }
    }
}
