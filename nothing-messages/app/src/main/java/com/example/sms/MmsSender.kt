package com.example.sms

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.klinker.android.send_message.Message
import com.klinker.android.send_message.Settings
import com.klinker.android.send_message.Transaction
import java.io.File
import java.io.FileOutputStream

object MmsSender {
    private const val TAG = "Messaging"
    private const val MAX_IMAGE_DIMENSION = 1280
    private const val JPEG_QUALITY = 85

    fun compressImageToFile(context: Context, sourceUri: Uri): File? {
        Log.d(TAG, "Compressing image from URI: $sourceUri")
        return try {
            val input = context.contentResolver.openInputStream(sourceUri) ?: return null
            val original = BitmapFactory.decodeStream(input) ?: return null
            input.close()

            val scaled = scaleBitmap(original, MAX_IMAGE_DIMENSION)
            if (scaled !== original) original.recycle()

            val target = File(context.cacheDir, "mms_image_${System.currentTimeMillis()}.jpg")
            FileOutputStream(target).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (scaled !== original) scaled.recycle()
            Log.d(TAG, "Image compressed to: ${target.absolutePath}")
            target
        } catch (e: Exception) {
            Log.e(TAG, "Failed to compress image", e)
            null
        }
    }

    fun compressImageFile(sourceFile: File): File? {
        Log.d(TAG, "Compressing image file: ${sourceFile.absolutePath}")
        return try {
            val original = BitmapFactory.decodeFile(sourceFile.absolutePath) ?: return null
            val scaled = scaleBitmap(original, MAX_IMAGE_DIMENSION)
            if (scaled !== original) original.recycle()

            val target = File(sourceFile.parent, "mms_image_${System.currentTimeMillis()}.jpg")
            FileOutputStream(target).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (scaled !== original) scaled.recycle()
            Log.d(TAG, "Image compressed to: ${target.absolutePath}")
            target
        } catch (e: Exception) {
            Log.e(TAG, "Failed to compress image file", e)
            null
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap

        val ratio = minOf(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        val newWidth = (width * ratio).toInt().coerceAtLeast(1)
        val newHeight = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    fun send(
        context: Context,
        recipient: String,
        attachmentPath: String,
        mimeType: String,
        text: String = "",
        messageId: String
    ): Boolean {
        Log.d(TAG, "MMS send started for recipient: $recipient, type: $mimeType")
        val file = File(attachmentPath)
        if (!file.exists()) {
            Log.e(TAG, "Attachment file does not exist: $attachmentPath")
            return false
        }

        return try {
            val settings = Settings()
            settings.useSystemSending = true
            settings.deliveryReports = true
            val transaction = Transaction(context, settings)
            
            Log.d(TAG, "Transaction created, system sending: ${settings.useSystemSending}")

            // Set explicit receivers with message ID
            transaction.setExplicitBroadcastForSentMms(android.content.Intent(context, NothingMmsSentReceiver::class.java).apply {
                putExtra("message_id", messageId)
            })

            val messageText = text.ifBlank { " " }
            val message = Message(messageText, recipient)
            
            Log.d(TAG, "Message prepared for $recipient with text: '$messageText'")

            when {
                mimeType.startsWith("image/") -> {
                    Log.d(TAG, "Adding image attachment: ${file.name}")
                    message.addMedia(file.readBytes(), mimeType, file.name)
                }
                mimeType.startsWith("video/") -> {
                    Log.d(TAG, "Adding video attachment: ${file.name}")
                    message.addMedia(file.readBytes(), mimeType, file.name)
                }
                mimeType.startsWith("audio/") -> {
                    Log.d(TAG, "Adding audio attachment: ${file.name}")
                    message.addMedia(file.readBytes(), mimeType, file.name)
                }
                else -> {
                    Log.d(TAG, "Adding generic attachment: ${file.name}, type: $mimeType")
                    message.addMedia(file.readBytes(), mimeType, file.name)
                }
            }

            transaction.sendNewMessage(message, Transaction.NO_THREAD_ID)
            Log.d(TAG, "MMS transaction initiated")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send MMS", e)
            false
        }
    }
}
