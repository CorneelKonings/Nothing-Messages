package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.example.ui.components.NothingDotMatrixText
import kotlinx.coroutines.launch
import android.util.Log

import android.content.Context
import android.content.ContextWrapper
import android.app.Activity

private fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

@Composable
fun LoginScreen(
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val activityContext = context.findActivity() ?: context
    val scope = rememberCoroutineScope()
    val credentialManager = CredentialManager.create(context)

    val authorizationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            try {
                val authorizationResult = Identity.getAuthorizationClient(context)
                    .getAuthorizationResultFromIntent(activityResult.data)
                authorizationResult.accessToken?.let { token ->
                    viewModel.syncGoogleContacts(token)
                }
            } catch (e: Exception) {
                Log.e("LoginScreen", "Failed to get authorization result", e)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        NothingDotMatrixText(
            text = "NOTHING",
            dotSize = 4.dp,
            charSpacing = 6.dp,
            activeColor = MaterialTheme.colorScheme.onBackground
        )
        
        NothingDotMatrixText(
            text = "Messages",
            dotSize = 2.dp,
            charSpacing = 3.dp,
            activeColor = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(48.dp))

        Text(
            text = "Refined messaging. Sign in to import your Google contacts and sync your profile.",
            fontSize = 14.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        Spacer(modifier = Modifier.height(64.dp))

        // Google Login Button
        Button(
            onClick = {
                Log.d("LoginScreen", "Button Clicked! Starting sign-in flow. Context: ${context.javaClass.name}, ActivityContext: ${activityContext.javaClass.name}")
                scope.launch {
                    try {
                        Log.d("LoginScreen", "Building GetGoogleIdOption")
                        val googleIdOption = GetGoogleIdOption.Builder()
                            .setFilterByAuthorizedAccounts(false)
                            .setServerClientId("835177013409-790e21mf0bf2a28l3dnc8gu85nsda0oq.apps.googleusercontent.com") // Replace with actual web client ID
                            .setAutoSelectEnabled(false)
                            .build()
                            
                        // Note: To request contact scope, we would typically use GetSignInWithGoogleOption 
                        // and add scopes, but currently we inform the user the account sync includes contacts.

                        Log.d("LoginScreen", "Building GetCredentialRequest")
                        val request = GetCredentialRequest.Builder()
                            .addCredentialOption(googleIdOption)
                            .build()

                        Log.d("LoginScreen", "Calling getCredential...")
                        val result = credentialManager.getCredential(activityContext, request)
                        val credential = result.credential
                        Log.d("LoginScreen", "Credential retrieved: ${credential.javaClass.name}")
                        
                        if (credential is androidx.credentials.CustomCredential && credential.type == com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                            Log.d("LoginScreen", "CustomCredential is Google ID Token Credential")
                            val googleIdTokenCredential = com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.createFrom(credential.data)
                            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                            Log.d("LoginScreen", "Signing in with Firebase...")
                            FirebaseAuth.getInstance().signInWithCredential(firebaseCredential)
                                .addOnCompleteListener { task ->
                                    if (task.isSuccessful) {
                                        Log.d("LoginScreen", "Firebase sign in successful!")
                                        FirebaseAuth.getInstance().currentUser?.let { user ->
                                            viewModel.onUserLoggedIn(user)
                                            
                                            // Request additional scopes for Contacts
                                            val requestedScopes = listOf(Scope("https://www.googleapis.com/auth/contacts.readonly"))
                                            val authRequest = AuthorizationRequest.builder()
                                                .setRequestedScopes(requestedScopes)
                                                .build()
                                            
                                            val activity = activityContext as? Activity
                                            if (activity != null) {
                                                Identity.getAuthorizationClient(activity)
                                                    .authorize(authRequest)
                                                    .addOnSuccessListener { result ->
                                                        if (result.hasResolution()) {
                                                            val intentSenderRequest = IntentSenderRequest.Builder(result.pendingIntent!!.intentSender).build()
                                                            authorizationLauncher.launch(intentSenderRequest)
                                                        } else {
                                                            result.accessToken?.let { token ->
                                                                viewModel.syncGoogleContacts(token)
                                                            }
                                                        }
                                                    }
                                                    .addOnFailureListener { e ->
                                                        Log.e("LoginScreen", "Authorization request failed", e)
                                                    }
                                            }
                                        }
                                    } else {
                                        Log.e("LoginScreen", "Firebase sign in failed", task.exception)
                                        viewModel.enterGuestMode(true)
                                    }
                                }
                        } else {
                            Log.e("LoginScreen", "Invalid credential type: ${credential.javaClass.name}")
                            viewModel.enterGuestMode(true)
                        }
                    } catch (e: androidx.credentials.exceptions.GetCredentialException) {
                        Log.e("LoginScreen", "GetCredentialException during credential request: ${e.errorMessage}", e)
                        viewModel.enterGuestMode(true)
                    } catch (e: Throwable) {
                        Log.e("LoginScreen", "Unexpected error during login", e)
                        viewModel.enterGuestMode(true)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black
            )
        ) {
            Text(
                text = "Sign in with Google",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Continue as Guest Button
        OutlinedButton(
            onClick = { viewModel.enterGuestMode(true) },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(28.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onBackground
            )
        ) {
            Text(
                text = "Continue as guest",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Your data remains local. Authenticate to sync across Nothing devices.",
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = 14.sp
        )
    }
}
