package com.example.data.service

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiService {
    private const val TAG = "GeminiService"
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun rewrite(
        apiKey: String,
        action: String,
        text: String,
        customPrompt: String? = null,
        useProxy: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        val prompt = if (customPrompt != null) {
            "$customPrompt\n\nInput text:\n$text"
        } else {
            getPromptForAction(action, text)
        }

        if (useProxy) {
            try {
                val response = NetworkClient.apiService.getGeminiResponse(AiRequest(prompt))
                return@withContext response.text
            } catch (e: Exception) {
                return@withContext "Error via Secure Backend: ${e.localizedMessage ?: "Unknown network error"}"
            }
        }

        if (apiKey.isBlank()) {
            return@withContext "Error: API Key is empty. Please configure it in Settings."
        }

        val models = listOf("gemini-3.5-flash", "gemini-2.0-flash")
        var lastErrorMsg = "Error: No response from Gemini."

        for (model in models) {
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
                
                val systemInstructionText = "You are a professional, sleek, and direct writing assistant integrated inside Nothing OS Messages. Your output should contain ONLY the rewritten message text. Do NOT add introductions, explanations, quotes, or conversational filler. Output the raw text only."

                val requestBodyJson = JSONObject()
                    .put("contents", JSONArray().put(
                        JSONObject().put("parts", JSONArray().put(
                            JSONObject().put("text", prompt)
                        ))
                    ))
                    .put("systemInstruction", JSONObject().put("parts", JSONArray().put(
                        JSONObject().put("text", systemInstructionText)
                    )))
                    .toString()

                val mediaType = "application/json; charset=utf-8".toMediaType()
                val requestBody = requestBodyJson.toRequestBody(mediaType)

                val request = Request.Builder()
                    .url(url)
                    .post(requestBody)
                    .build()

                Log.d(TAG, "Rewrite API Request URL with $model: https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=[REDACTED]")

                client.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string() ?: ""
                    
                    Log.d(TAG, "Rewrite API Response Code for $model: ${response.code}")
                    
                    if (!response.isSuccessful) {
                        Log.e(TAG, "Request failed for $model: ${response.code} - $responseBody")
                        
                        val errMsg = try {
                            JSONObject(responseBody).optJSONObject("error")?.optString("message") ?: "Unknown error"
                        } catch (e: Exception) {
                            "Unknown error"
                        }
                        
                        if (response.code == 401) {
                            return@withContext "Authentication failed.\n\nPossible causes:\n• Invalid API key\n• API key belongs to another Google project\n• Wrong endpoint\n• Incorrect request format\n• API not enabled"
                        }
                        
                        if (model != models.last()) {
                            Log.w(TAG, "Model $model failed with code ${response.code}: $errMsg. Retrying with next model...")
                            lastErrorMsg = "Error: $errMsg (from $model)"
                            return@use // try next model in the list
                        }
                        
                        return@withContext "Error: $errMsg"
                    }

                    val responseJson = JSONObject(responseBody)
                    val candidates = responseJson.optJSONArray("candidates")
                    if (candidates != null && candidates.length() > 0) {
                        val firstCandidate = candidates.optJSONObject(0)
                        val content = firstCandidate?.optJSONObject("content")
                        val parts = content?.optJSONArray("parts")
                        if (parts != null && parts.length() > 0) {
                            val textStr = parts.optJSONObject(0)?.optString("text")
                            if (!textStr.isNullOrEmpty()) {
                                return@withContext textStr.trim()
                            }
                        }
                    }
                    
                    // Fallback just in case
                    val steps = responseJson.optJSONArray("steps")
                    if (steps != null) {
                        for (i in 0 until steps.length()) {
                            val step = steps.optJSONObject(i) ?: continue
                            val modelOutput = step.optJSONObject("modelOutput") ?: step.optJSONObject("model_output") ?: continue
                            val contentArray = modelOutput.optJSONArray("content") ?: modelOutput.optJSONArray("contents") ?: continue
                            for (j in 0 until contentArray.length()) {
                                val contentItem = contentArray.optJSONObject(j) ?: continue
                                val parts = contentItem.optJSONArray("parts")
                                if (parts != null && parts.length() > 0) {
                                    val textStr = parts.optJSONObject(0)?.optString("text")
                                    if (!textStr.isNullOrEmpty()) {
                                        return@withContext textStr.trim()
                                    }
                                }
                            }
                        }
                    }
                    lastErrorMsg = "Error: No response from Gemini model $model."
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception during call with $model", e)
                lastErrorMsg = "Error: ${e.localizedMessage ?: "Network error occurred."}"
            }
        }
        return@withContext lastErrorMsg
    }

    private fun getPromptForAction(action: String, text: String): String {
        return when (action.lowercase()) {
            "rewrite" -> "Rewrite this text to be clearer, elegant, and more polished: \"$text\""
            "make more formal" -> "Rewrite this text to be professional, polite, and business-formal: \"$text\""
            "make friendlier" -> "Rewrite this text to be warm, friendly, and inviting: \"$text\""
            "shorten" -> "Shorten this text to be highly concise and brief: \"$text\""
            "expand" -> "Expand this text slightly, adding natural details: \"$text\""
            "fix grammar" -> "Fix all grammar, spelling, and punctuation errors in this text while keeping the exact meaning: \"$text\""
            "translate" -> "Detect the language. If it is English, translate to Spanish. If it is not English, translate to English. Maintain the exact original tone: \"$text\""
            "summarize" -> "Provide a highly concise summary of this text in one sentence: \"$text\""
            "change tone" -> "Rewrite this text in a confident, crisp, and direct tone: \"$text\""
            "continue writing" -> "Continue writing this text logically, keeping the same style and voice, and complete the thought: \"$text\""
            else -> "Polish this text: \"$text\""
        }
    }

    suspend fun analyzeNote(
        apiKey: String,
        noteText: String,
        useProxy: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        val systemPrompt = """
            You are a smart AI notes assistant inside Nothing OS Messages. 
            Analyze the user's note text and classify it into one of these categories:
            - Note (general note, no action needed)
            - Reminder (requires a task and a date/time)
            - Alarm (requires a target time)
            - Email (contains an email address or request to draft an email)
            - Calendar (an event with a title, date, and/or time)

            Return the result strictly as a JSON object with the following fields:
            - category: "Notes" or "Reminders" or "Alarms" or "Emails" or "Calendar"
            - text: The refined main text or description of the note.
            - targetTime: (For Alarm/Reminder/Calendar) A string representation of the target time or date, like "07:30 AM" or "2026-07-15 14:00" or null if not applicable.
            - recipientEmail: (For Emails) Recipient email address or null if not found.
            - emailSubject: (For Emails) Subject of the email or null if not applicable.
            - emailBody: (For Emails) Body of the email draft or null if not applicable.
            - eventTitle: (For Calendar) Title of the calendar event or null if not applicable.
            - eventStart: (For Calendar) Start time/date string or null if not applicable.
            - eventEnd: (For Calendar) End time/date string or null if not applicable.
            - explanation: A short, 1-sentence friendly explanation of how you analyzed this (e.g. "Scheduled alarm for 7:30 AM based on your note.").

            Provide ONLY the raw JSON string. Do NOT wrap in markdown code blocks. Do NOT add any extra text or conversational response.
        """.trimIndent()

        if (useProxy) {
            try {
                val fullPrompt = "$systemPrompt\n\nUser Note:\n\"$noteText\""
                val response = NetworkClient.apiService.getGeminiResponse(AiRequest(fullPrompt))
                return@withContext response.text
            } catch (e: Exception) {
                return@withContext createFallbackJson(noteText)
            }
        }

        if (apiKey.isBlank()) {
            return@withContext createFallbackJson(noteText)
        }

        val models = listOf("gemini-3.5-flash", "gemini-2.0-flash")

        for (model in models) {
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

                val requestBodyJson = JSONObject()
                    .put("contents", JSONArray().put(
                        JSONObject().put("parts", JSONArray().put(
                            JSONObject().put("text", "User Note:\n\"$noteText\"")
                        ))
                    ))
                    .put("systemInstruction", JSONObject().put("parts", JSONArray().put(
                        JSONObject().put("text", systemPrompt)
                    )))
                    .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
                    .toString()

                val mediaType = "application/json; charset=utf-8".toMediaType()
                val requestBody = requestBodyJson.toRequestBody(mediaType)

                val request = Request.Builder()
                    .url(url)
                    .post(requestBody)
                    .build()

                Log.d(TAG, "Analyze API Request URL with $model: https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=[REDACTED]")

                client.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string() ?: ""
                    
                    Log.d(TAG, "Analyze API Response Code for $model: ${response.code}")
                    
                    if (!response.isSuccessful) {
                        Log.e(TAG, "Analysis request failed for $model: ${response.code} - $responseBody")
                        
                        val errMsg = try {
                            JSONObject(responseBody).optJSONObject("error")?.optString("message") ?: "Unknown error"
                        } catch (e: Exception) {
                            "Unknown error"
                        }
                        
                        if (model != models.last()) {
                            Log.w(TAG, "Model $model failed with code ${response.code}: $errMsg. Retrying with next model...")
                            return@use // try next model in the list
                        }
                        
                        return@withContext createFallbackJson(noteText)
                    }

                    val responseJson = JSONObject(responseBody)
                    val candidates = responseJson.optJSONArray("candidates")
                    if (candidates != null && candidates.length() > 0) {
                        val firstCandidate = candidates.optJSONObject(0)
                        val content = firstCandidate?.optJSONObject("content")
                        val parts = content?.optJSONArray("parts")
                        if (parts != null && parts.length() > 0) {
                            val textStr = parts.optJSONObject(0)?.optString("text")
                            if (!textStr.isNullOrEmpty()) {
                                return@withContext textStr.trim()
                            }
                        }
                    }
                    
                    // Fallback just in case
                    val steps = responseJson.optJSONArray("steps")
                    if (steps != null) {
                        for (i in 0 until steps.length()) {
                            val step = steps.optJSONObject(i) ?: continue
                            val modelOutput = step.optJSONObject("modelOutput") ?: step.optJSONObject("model_output") ?: continue
                            val contentArray = modelOutput.optJSONArray("content") ?: modelOutput.optJSONArray("contents") ?: continue
                            for (j in 0 until contentArray.length()) {
                                val contentItem = contentArray.optJSONObject(j) ?: continue
                                val parts = contentItem.optJSONArray("parts")
                                if (parts != null && parts.length() > 0) {
                                    val textStr = parts.optJSONObject(0)?.optString("text")
                                    if (!textStr.isNullOrEmpty()) {
                                        return@withContext textStr.trim()
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception during analysis with $model", e)
            }
        }
        return@withContext createFallbackJson(noteText)
    }

    private fun createFallbackJson(noteText: String): String {
        val lowercase = noteText.lowercase()
        val category: String
        var targetTime: String? = null
        var recipientEmail: String? = null
        var emailSubject: String? = null
        var emailBody: String? = null
        var eventTitle: String? = null
        var eventStart: String? = null
        val explanation: String

        when {
            lowercase.contains("alarm") || lowercase.contains("wake me") -> {
                category = "Alarms"
                val alarmRegex = """(\d{1,2}):?(\d{2})?\s*(am|pm)?""".toRegex()
                val match = alarmRegex.find(lowercase)
                targetTime = match?.value ?: "07:00 AM"
                explanation = "Scheduled alarm for $targetTime based on keywords."
            }
            lowercase.contains("remind") || lowercase.contains("reminder") -> {
                category = "Reminders"
                val reminderRegex = """(\d{1,2}):?(\d{2})?\s*(am|pm)?""".toRegex()
                targetTime = reminderRegex.find(lowercase)?.value ?: "Tomorrow 09:00 AM"
                explanation = "Added reminder for $targetTime."
            }
            lowercase.contains("@") || lowercase.contains("email") || lowercase.contains("mail") -> {
                category = "Emails"
                val emailRegex = """\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b""".toRegex()
                recipientEmail = emailRegex.find(noteText)?.value ?: "draft@example.com"
                emailSubject = "Note draft"
                emailBody = noteText
                explanation = "Created draft email for $recipientEmail."
            }
            lowercase.contains("calendar") || lowercase.contains("meeting") || lowercase.contains("event") -> {
                category = "Calendar"
                eventTitle = noteText.substringBefore(" at").substringBefore(" on")
                eventStart = "Tomorrow 10:00 AM"
                explanation = "Added meeting/event to calendar list."
            }
            else -> {
                category = "Notes"
                explanation = "Saved to your general notes."
            }
        }

        return JSONObject()
            .put("category", category)
            .put("text", noteText)
            .put("targetTime", targetTime ?: JSONObject.NULL)
            .put("recipientEmail", recipientEmail ?: JSONObject.NULL)
            .put("emailSubject", emailSubject ?: JSONObject.NULL)
            .put("emailBody", emailBody ?: JSONObject.NULL)
            .put("eventTitle", eventTitle ?: JSONObject.NULL)
            .put("eventStart", eventStart ?: JSONObject.NULL)
            .put("explanation", explanation)
            .toString()
    }
}
