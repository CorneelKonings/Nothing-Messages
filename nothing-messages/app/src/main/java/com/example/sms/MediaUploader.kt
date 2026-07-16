package com.example.sms

import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

object MediaUploader {
    private val client = OkHttpClient()

    suspend fun uploadToImgbb(file: File): String? = suspendCoroutine { continuation ->
        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("key", "e6f38f2ecae99aa7be3bd3baadf1f9ee")
            .addFormDataPart("image", file.name, file.asRequestBody("image/*".toMediaTypeOrNull()))
            .build()

        val request = Request.Builder()
            .url("https://api.imgbb.com/1/upload")
            .post(requestBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resume(null)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val respBody = response.body?.string()
                    if (respBody != null && response.isSuccessful) {
                        val json = JSONObject(respBody)
                        if (json.optBoolean("success")) {
                            val data = json.getJSONObject("data")
                            val url = data.getString("url")
                            continuation.resume(url)
                            return
                        }
                    }
                    continuation.resume(null)
                } catch (e: Exception) {
                    continuation.resume(null)
                }
            }
        })
    }

    suspend fun uploadToUploadcare(file: File): String? = suspendCoroutine { continuation ->
        android.util.Log.d("MediaUploader", "Starting Uploadcare upload for file: ${file.absolutePath}, size: ${file.length()}")
        val mimeType = if (file.name.endsWith(".m4a")) "audio/mp4" else "application/octet-stream"
        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("UPLOADCARE_PUB_KEY", "ea8dedb3084100dfaa69")
            .addFormDataPart("UPLOADCARE_STORE", "1")
            .addFormDataPart("file", file.name, file.asRequestBody(mimeType.toMediaTypeOrNull()))
            .build()

        val request = Request.Builder()
            .url("https://upload.uploadcare.com/base/")
            .post(requestBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                android.util.Log.e("MediaUploader", "Uploadcare upload failed", e)
                continuation.resume(null)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val respBody = response.body?.string()
                    android.util.Log.d("MediaUploader", "Uploadcare response: ${response.code}, body: $respBody")
                    if (respBody != null && response.isSuccessful) {
                        val json = JSONObject(respBody)
                        if (json.has("file")) {
                            val uuid = json.getString("file")
                            val finalUrl = "https://4qr310b12x.ucarecd.net/$uuid/${file.name}"
                            android.util.Log.d("MediaUploader", "Uploadcare success, URL: $finalUrl")
                            continuation.resume(finalUrl)
                            return
                        }
                    }
                    android.util.Log.e("MediaUploader", "Uploadcare failed to parse success response")
                    continuation.resume(null)
                } catch (e: Exception) {
                    android.util.Log.e("MediaUploader", "Uploadcare processing error", e)
                    continuation.resume(null)
                }
            }
        })
    }
}
