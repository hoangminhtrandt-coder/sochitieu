package com.example.sync

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "AndroidAuthGateway"

fun FirebaseUser.toAuthUser(): AuthUser {
    val resolvedName = displayName?.takeIf { it.isNotBlank() }
        ?: email?.substringBefore("@")
        ?: "Tài khoản Google"
    return AuthUser(
        uid = uid,
        displayName = resolvedName,
        email = email ?: "",
        photoUrl = photoUrl?.toString()
    )
}

class AndroidFirebaseAuthGateway(
    private val appContext: Context,
    private val webClientId: String,
    private val currentActivityProvider: () -> Activity?,
    private val authProvider: () -> FirebaseAuth = { Firebase.auth }
) : AuthGateway {

    private val isFirebaseInitialized: Boolean
        get() = FirebaseApp.getApps(appContext).isNotEmpty()

    private val auth: FirebaseAuth by lazy { authProvider() }

    private val credentialManager by lazy { CredentialManager.create(appContext) }

    override val currentUser: AuthUser?
        get() = if (isFirebaseInitialized) auth.currentUser?.toAuthUser() else null

    override fun authStateFlow(): Flow<AuthUser?> {
        if (!isFirebaseInitialized) return flowOf(null)
        return callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                trySend(firebaseAuth.currentUser?.toAuthUser())
            }
            auth.addAuthStateListener(listener)
            awaitClose { auth.removeAuthStateListener(listener) }
        }
    }

    override suspend fun attemptAutoSignIn(): AuthUser? {
        if (!isFirebaseInitialized) return null
        auth.currentUser?.let { return it.toAuthUser() }
        if (webClientId.isBlank()) return null

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val contextToUse: Context = currentActivityProvider() ?: appContext
            val result = credentialManager.getCredential(contextToUse, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                authResult.user?.toAuthUser() ?: auth.currentUser?.toAuthUser()
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun signInWithGoogle(): GoogleSignInResult {
        if (webClientId.isBlank()) {
            return GoogleSignInResult.Error("Thiếu cấu hình Google Sign-In (default_web_client_id)")
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val activity = currentActivityProvider()
                ?: return GoogleSignInResult.Error("Cần Activity context để mở hộp thoại đăng nhập Google")
            val result = credentialManager.getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val user = authResult.user?.toAuthUser() ?: auth.currentUser?.toAuthUser()
                if (user != null) {
                    GoogleSignInResult.Success(user)
                } else {
                    GoogleSignInResult.Error("Không thể xác thực tài khoản Google.")
                }
            } else {
                GoogleSignInResult.Error("Định dạng thông tin đăng nhập không hợp lệ")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            GoogleSignInResult.Cancelled
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            GoogleSignInResult.Error(e.localizedMessage ?: "Đăng nhập Google thất bại. Vui lòng thử lại.")
        }
    }

    override suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                if (isFirebaseInitialized) {
                    auth.signOut()
                }
            }
        }
    }
}
