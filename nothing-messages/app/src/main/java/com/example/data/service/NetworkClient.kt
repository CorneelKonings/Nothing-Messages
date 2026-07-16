package com.example.data.service

import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

// Data classes matching your backend JSON structure
data class AiRequest(val prompt: String)
data class AiResponse(val text: String)

interface BackendApiService {
    @POST("api/generate") // Points to your secure backend endpoint
    suspend fun getGeminiResponse(@Body request: AiRequest): AiResponse
}

object NetworkClient {
    private var baseUrl: String = "https://your-secure-backend-domain.com" // Change to your server URL

    fun updateBaseUrl(newUrl: String) {
        val trimmed = newUrl.trim()
        if (trimmed.isNotBlank()) {
            baseUrl = trimmed
            // Re-create the service if URL changes
            _apiService = createApiService(trimmed)
        }
    }

    private fun createApiService(url: String): BackendApiService {
        val sanitizedUrl = if (url.endsWith("/")) url else "$url/"
        val finalUrl = if (sanitizedUrl.startsWith("http://") || sanitizedUrl.startsWith("https://")) {
            sanitizedUrl
        } else {
            "https://$sanitizedUrl"
        }
        return try {
            Retrofit.Builder()
                .baseUrl(finalUrl)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(BackendApiService::class.java)
        } catch (e: Exception) {
            // Fallback default
            Retrofit.Builder()
                .baseUrl("https://your-secure-backend-domain.com/")
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(BackendApiService::class.java)
        }
    }

    private var _apiService: BackendApiService? = null

    val apiService: BackendApiService
        get() {
            if (_apiService == null) {
                _apiService = createApiService(baseUrl)
            }
            return _apiService!!
        }
}
