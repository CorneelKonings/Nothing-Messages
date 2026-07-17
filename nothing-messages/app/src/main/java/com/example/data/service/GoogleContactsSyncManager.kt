package com.example.data.service

import android.content.Context
import android.util.Log
import com.example.data.model.ChatEntity
import com.example.data.repository.MessageRepository
import com.google.api.client.http.HttpRequestInitializer
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.people.v1.PeopleService
import com.google.api.services.people.v1.model.ListConnectionsResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class GoogleContactsSyncManager(private val context: Context) {
    private val repository = MessageRepository(context)

    suspend fun syncContacts(accessToken: String) = withContext(Dispatchers.IO) {
        try {
            val transport = NetHttpTransport()
            val jsonFactory = GsonFactory.getDefaultInstance()
            
            val requestInitializer = HttpRequestInitializer { request ->
                request.headers.authorization = "Bearer $accessToken"
            }
            
            val peopleService = PeopleService.Builder(transport, jsonFactory, requestInitializer)
                .setApplicationName("Nothing Messages")
                .build()

            var nextPageToken: String? = null
            do {
                val response: ListConnectionsResponse = peopleService.people().connections()
                    .list("people/me")
                    .setPersonFields("names,phoneNumbers,photos,emailAddresses")
                    .setPageToken(nextPageToken)
                    .execute()

                val connections = response.connections ?: emptyList()
                connections.forEach { person ->
                    val name = person.names?.firstOrNull()?.displayName ?: "Unknown"
                    val phone = person.phoneNumbers?.firstOrNull()?.value ?: ""
                    val photoUrl = person.photos?.firstOrNull { it.metadata?.primary == true }?.url 
                        ?: person.photos?.firstOrNull()?.url
                    val email = person.emailAddresses?.firstOrNull()?.value ?: ""

                    if (phone.isNotBlank()) {
                        // Clean phone number for matching
                        val cleanPhone = phone.replace(" ", "").replace("-", "")
                        
                        // Check if chat already exists
                        val existing = repository.getChatByPhoneSync(cleanPhone)
                        if (existing == null) {
                            val chat = ChatEntity(
                                id = UUID.randomUUID().toString(),
                                contactName = name,
                                contactPhone = cleanPhone,
                                avatarColor = 0xFF424242.toInt(),
                                isPinned = false,
                                isArchived = false,
                                unreadCount = 0,
                                lastMessage = "Imported from Google",
                                lastMessageTime = System.currentTimeMillis(),
                                contactPhotoUri = photoUrl,
                                email = email
                            )
                            repository.insertChatSync(chat)
                        } else if (existing.contactName == existing.contactPhone || existing.contactName == "Unknown") {
                            // Update name and other details if it was just a number or unknown
                            repository.updateChat(existing.copy(
                                contactName = name,
                                contactPhotoUri = photoUrl ?: existing.contactPhotoUri,
                                email = email.ifBlank { existing.email }
                            ))
                        }
                    }
                }
                nextPageToken = response.nextPageToken
            } while (nextPageToken != null)
            
            Log.d("GoogleContactsSync", "Sync completed successfully")
        } catch (e: Exception) {
            Log.e("GoogleContactsSync", "Error syncing contacts", e)
        }
    }
}
