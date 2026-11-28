package com.example.sync

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

private const val TAG = "AndroidAuthGateway"
private val KNOWN_ANDROID_SHA1S = setOf(
    "28:DD:FB:EB:22:2B:EA:A2:13:C5:D2:00:27:9A:09:0A:8A:69:AE:3B",
    "CD:2C:00:D9:3A:74:FB:38:8E:90:CA:96:27:13:78:02:96:99:D1:85",
    "70:C8:B2:FD:70:73:F0:7E:C7:97:9E:EB:C6:2E:0E:73:52:8C:1E:F4"
)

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
    private val _authState = MutableStateFlow<AuthUser?>(null)
    private var listenerRegistered = false

    override val currentUser: AuthUser?
        get() = if (isFirebaseInitialized) {
            ensureListenerRegistered()
            auth.currentUser?.toAuthUser() ?: _authState.value
        } else {
            _authState.value
        }

    override fun authStateFlow(): Flow<AuthUser?> {
        if (!isFirebaseInitialized) return _authState
        return callbackFlow {
            ensureListenerRegistered()
            trySend(auth.currentUser?.toAuthUser() ?: _authState.value)
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                val user = firebaseAuth.currentUser?.toAuthUser()
                _authState.value = user
                trySend(user)
            }
            auth.addAuthStateListener(listener)
            awaitClose { auth.removeAuthStateListener(listener) }
        }.onStart {
            if (isFirebaseInitialized) {
                emit(auth.currentUser?.toAuthUser() ?: _authState.value)
            }
        }
    }

    private fun ensureListenerRegistered() {
        if (listenerRegistered || !isFirebaseInitialized) return
        listenerRegistered = true
        _authState.value = auth.currentUser?.toAuthUser()
        auth.addAuthStateListener { firebaseAuth ->
            _authState.value = firebaseAuth.currentUser?.toAuthUser()
        }
    }

    override suspend fun attemptAutoSignIn(): AuthUser? {
        if (!isFirebaseInitialized) return null
        ensureListenerRegistered()
        auth.currentUser?.toAuthUser()?.let {
            _authState.value = it
            return it
        }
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
            signInFirebaseWithCredential(result.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun signInWithGoogle(): GoogleSignInResult {
        if (!isFirebaseInitialized) {
            return GoogleSignInResult.Error("Firebase Android chưa được khởi tạo (kiểm tra app/google-services.json).")
        }
        if (webClientId.isBlank()) {
            return GoogleSignInResult.Error("Thiếu cấu hình Google Sign-In (default_web_client_id).")
        }
        ensureListenerRegistered()

        return try {
            val activity = currentActivityProvider()
                ?: return GoogleSignInResult.Error("Cần Activity context để mở hộp thoại đăng nhập Google.")
            val result = requestInteractiveCredential(activity)
            val user = signInFirebaseWithCredential(result.credential)
            if (user != null) {
                GoogleSignInResult.Success(user)
            } else {
                GoogleSignInResult.Error("Không thể xác thực tài khoản Google với Firebase.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Failed to parse Google ID token", e)
            GoogleSignInResult.Error("Không đọc được mã xác thực Google ID: ${e.localizedMessage ?: "Token không hợp lệ"}")
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled or rejected: ${e.message}", e)
            val sha1 = currentSigningSha1(appContext)
            val rawMessage = e.message.orEmpty()
            val looksLikeBackendError = rawMessage.contains("28444") ||
                rawMessage.contains("Developer", ignoreCase = true) ||
                rawMessage.contains("16:") ||
                rawMessage.contains("10:") ||
                rawMessage.contains("blocked", ignoreCase = true)
            if (looksLikeBackendError || (sha1 != null && KNOWN_ANDROID_SHA1S.none { it.equals(sha1, ignoreCase = true) })) {
                val shaHint = sha1?.let { "\n• SHA-1 bản APK hiện tại: $it" }.orEmpty()
                GoogleSignInResult.Error(
                    "Google đã từ chối hoặc hủy phiên đăng nhập (thường do SHA-1 của bản APK chưa được thêm vào Firebase Console -> Project Settings -> Android app ${appContext.packageName}).$shaHint"
                )
            } else {
                GoogleSignInResult.Cancelled
            }
        } catch (e: NoCredentialException) {
            Log.e(TAG, "No Google credential available", e)
            val sha1 = currentSigningSha1(appContext)
            val shaHint = sha1?.let { "\n• SHA-1 bản APK hiện tại: $it" }.orEmpty()
            GoogleSignInResult.Error(
                "Không tìm thấy hoặc không xác thực được tài khoản Google trên thiết bị này. Kiểm tra tài khoản Google trên máy và chứng chỉ SHA-1 trên Firebase Console.$shaHint\nChi tiết: ${e.localizedMessage ?: e.type}"
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager error: ${e.type} - ${e.message}", e)
            val sha1 = currentSigningSha1(appContext)
            val shaHint = sha1?.let { "\n• SHA-1 bản APK: $it" }.orEmpty()
            GoogleSignInResult.Error(
                "Đăng nhập Google thất bại (${e.localizedMessage ?: e.type}).$shaHint"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            GoogleSignInResult.Error(e.localizedMessage ?: "Đăng nhập Google thất bại. Vui lòng thử lại.")
        }
    }

    private suspend fun requestInteractiveCredential(activity: Activity): GetCredentialResponse {
        val manager = CredentialManager.create(activity)
        val primaryOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build()
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(primaryOption)
            .build()

        return try {
            manager.getCredential(activity, primaryRequest)
        } catch (e: GetCredentialException) {
            val shouldFallback = e is NoCredentialException ||
                e is GetCredentialUnsupportedException ||
                e is GetCredentialProviderConfigurationException
            if (!shouldFallback) throw e

            Log.w(TAG, "Primary Sign-In option failed (${e.type}), falling back to GetGoogleIdOption", e)
            val fallbackOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(fallbackOption)
                .build()
            manager.getCredential(activity, fallbackRequest)
        }
    }

    private suspend fun signInFirebaseWithCredential(cred: Credential): AuthUser? {
        if (cred !is CustomCredential || cred.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw IllegalStateException("Định dạng thông tin đăng nhập không hợp lệ (${cred.type})")
        }
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val authResult = auth.signInWithCredential(
            GoogleAuthProvider.getCredential(token, null)
        ).await()
        val user = authResult.user?.toAuthUser() ?: auth.currentUser?.toAuthUser()
        if (user != null) {
            _authState.value = user
        }
        return user
    }

    private fun currentSigningSha1(context: Context): String? {
        return try {
            val pm = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                info.signingInfo?.let {
                    if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory
                }
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
            }
            val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return null
            MessageDigest.getInstance("SHA-1")
                .digest(certBytes)
                .joinToString(":") { "%02X".format(it) }
        } catch (_: Exception) {
            null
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
                _authState.value = null
            }
        }
    }
}
