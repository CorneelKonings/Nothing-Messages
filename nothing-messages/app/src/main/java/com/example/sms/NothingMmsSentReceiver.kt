package com.example.sms

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.database.AppDatabase
import com.klinker.android.send_message.MmsSentReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NothingMmsSentReceiver : MmsSentReceiver() {
    override fun onMessageStatusUpdated(context: Context, intent: Intent, resultCode: Int) {
        val messageId = intent.getStringExtra("message_id") ?: return
        Log.d("Messaging", "MMS status updated for message: $messageId, resultCode: $resultCode")
        
        val database = AppDatabase.getDatabase(context)
        val messageDao = database.messageDao()
        
        CoroutineScope(Dispatchers.IO).launch {
            if (resultCode == android.app.Activity.RESULT_OK) {
                Log.d("Messaging", "MMS sent successfully: $messageId")
                messageDao.updateMessageStatus(messageId, "SENT")
            } else {
                Log.e("Messaging", "MMS send failed: $messageId, resultCode: $resultCode")
                messageDao.updateMessageStatus(messageId, "FAILED")
            }
        }
    }
}
