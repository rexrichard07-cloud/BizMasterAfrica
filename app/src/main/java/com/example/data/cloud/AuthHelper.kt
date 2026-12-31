package com.example.data.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object AuthHelper {
    private const val TAG = "AuthHelper"

    private fun webClientId(context: Context): String? {
        return runCatching {
            val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
            if (resId != 0) context.getString(resId).takeIf { it.isNotBlank() } else null
        }.getOrNull()
    }

    fun currentUser(): CloudAuthUser? {
        val u = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return null
        return CloudAuthUser(
            uid = u.uid,
            email = u.email ?: "",
            displayName = u.displayName ?: u.email?.substringBefore("@") ?: "Business User",
            emailVerified = u.isEmailVerified
        )
    }

    suspend fun attemptAutoSignIn(context: Context): CloudAuthUser? {
        currentUser()?.let { return it }
        val activity = context.findActivity() ?: return null
        val clientId = webClientId(context) ?: return null
        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val result = credentialManager.getCredential(activity, request)
            signInWithGoogleCredential(result.credential)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: NoCredentialException) {
            null
        } catch (e: GetCredentialException) {
            Log.d(TAG, "Silent sign-in unavailable: ${e.message}")
            null
        } catch (e: Exception) {
            Log.w(TAG, "Silent sign-in failed", e)
            null
        }
    }

    suspend fun signInWithGoogle(context: Context): Result<CloudAuthUser> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Unable to open Google Sign-In from this context."))
        val clientId = webClientId(context)
            ?: return Result.failure(IllegalStateException("Google Sign-In is not configured yet (missing default_web_client_id)."))

        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetSignInWithGoogleOption.Builder(clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val user = signInWithGoogleCredential(result.credential)
                ?: return Result.failure(IllegalStateException("No Google ID token returned."))
            Result.success(user)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Sign-in cancelled."))
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Google sign-in error: ${e.type} - ${e.message}")
            Result.failure(IllegalStateException(e.message ?: "Google Sign-In failed."))
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected sign-in error", e)
            Result.failure(e)
        }
    }

    private suspend fun signInWithGoogleCredential(credential: androidx.credentials.Credential): CloudAuthUser? {
        if (credential !is CustomCredential) return null
        if (credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) return null
        val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
        val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCred).await()
        val u = authResult.user ?: return null
        return CloudAuthUser(
            uid = u.uid,
            email = u.email ?: "",
            displayName = u.displayName ?: u.email?.substringBefore("@") ?: "Business User",
            emailVerified = u.isEmailVerified
        )
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            runCatching { Firebase.auth.signOut() }
            runCatching {
                val cm = CredentialManager.create(context.applicationContext)
                cm.clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }
}
