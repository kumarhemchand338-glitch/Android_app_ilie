package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.util.findActivity
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class AuthRepository(
    private val auth: FirebaseAuth
) {
    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    suspend fun attemptAutoSignIn(context: Context): Boolean {
        if (auth.currentUser != null) return true
        val activity = context.findActivity() ?: return false
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return false
        }
        val credentialManager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                withTimeout(AUTH_TIMEOUT_MS) { auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await() }
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google auto sign-in failed (" + e.javaClass.simpleName + "): " + e.message, e)
            false
        }
    }

    suspend fun signInWithGoogleInteractive(context: Context): AuthOutcome {
        val activity = context.findActivity()
            ?: return AuthOutcome.Error("Unable to launch Google Sign-In without an Activity context.")
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return AuthOutcome.Error("Google Sign-In configuration missing: default_web_client_id not found.")
        }
        val credentialManager = CredentialManager.create(context)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = withTimeout(AUTH_TIMEOUT_MS) { auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await() }
                val user = result.user
                if (user != null) AuthOutcome.Success(user)
                else AuthOutcome.Error("Sign-in succeeded but user session is unavailable.")
            } else {
                AuthOutcome.Error("Unexpected credential type returned.")
            }
        } catch (e: TimeoutCancellationException) {
            AuthOutcome.Error("Google Sign-In timed out. Check your internet connection and try again.")
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            AuthOutcome.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed (" + e.javaClass.simpleName + "): " + e.message, e)
            AuthOutcome.Error(buildGoogleSignInError(e))
        }
    }

    private fun buildGoogleSignInError(error: Exception): String {
        val firebaseCode = (error as? com.google.firebase.auth.FirebaseAuthException)?.errorCode
        val details = generateSequence(error as Throwable?) { it.cause }
            .mapNotNull { cause ->
                cause.message?.takeIf { it.isNotBlank() }?.let { cause.javaClass.simpleName + ": " + it }
            }
            .distinct()
            .take(3)
            .joinToString(" → ")
        return buildString {
            append("Google Sign-In failed [" + error.javaClass.simpleName + "]")
            if (!firebaseCode.isNullOrBlank()) append(" (" + firebaseCode + ")")
            if (details.isNotBlank()) append(": " + details)
            else append(". Please check internet, Google Play services, OAuth client ID, and Firebase SHA-1/SHA-256.")
        }
    }

    suspend fun signInWithEmail(email: String, password: String): AuthOutcome {
        return try {
            val result = withTimeout(AUTH_TIMEOUT_MS) { auth.signInWithEmailAndPassword(email.trim(), password).await() }
            result.user?.let { AuthOutcome.Success(it) }
                ?: AuthOutcome.Error("Sign-in completed but the user session is unavailable.")
        } catch (e: TimeoutCancellationException) {
            AuthOutcome.Error("Sign-in timed out. Check your internet connection and try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-in failed: ${e.message}", e)
            AuthOutcome.Error(e.localizedMessage ?: "Unable to sign in. Check your email and password.")
        }
    }

    suspend fun createAccountWithEmail(email: String, password: String): AuthOutcome {
        return try {
            val result = withTimeout(AUTH_TIMEOUT_MS) { auth.createUserWithEmailAndPassword(email.trim(), password).await() }
            result.user?.let { AuthOutcome.Success(it) }
                ?: AuthOutcome.Error("Account was created but the user session is unavailable.")
        } catch (e: TimeoutCancellationException) {
            AuthOutcome.Error("Account creation timed out. Check your internet connection and try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Email account creation failed: ${e.message}", e)
            AuthOutcome.Error(e.localizedMessage ?: "Unable to create account. Please try again.")
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    suspend fun deleteAuthAccount(context: Context): Result<Unit> {
        return withContext(NonCancellable) {
            try {
                val user = auth.currentUser ?: return@withContext Result.failure(
                    IllegalStateException("No signed-in user")
                )
                user.delete().await()
                try {
                    CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
                } catch (_: Exception) { }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private companion object {
        const val TAG = "Auth"
        const val AUTH_TIMEOUT_MS = 20_000L
    }
}

sealed interface AuthOutcome {
    data class Success(val user: FirebaseUser) : AuthOutcome
    data object Cancelled : AuthOutcome
    data class Error(val message: String) : AuthOutcome
}
