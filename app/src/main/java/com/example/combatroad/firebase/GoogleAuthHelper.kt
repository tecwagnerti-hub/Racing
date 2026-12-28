package com.example.combatroad.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Suppress("DEPRECATION")
fun getAppSigningSha1(context: Context): String? = runCatching {
    val pm = context.packageManager
    val pkg = context.packageName
    val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        val signingInfo = info.signingInfo ?: return@runCatching null
        val signers = if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners
        } else {
            signingInfo.signingCertificateHistory
        }
        signers?.firstOrNull()?.toByteArray()
    } else {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
        info.signatures?.firstOrNull()?.toByteArray()
    } ?: return@runCatching null

    val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
    digest.joinToString(":") { "%02X".format(it) }
}.getOrNull()

private fun formatGoogleSignInHint(rawDetail: String, sha1: String?): String {
    val lower = rawDetail.lowercase()
    val looksLikeShaOrOauth =
        "28444" in lower ||
            "developer console" in lower ||
            "reauth" in lower ||
            "[16]" in lower ||
            "16:" in lower ||
            "sha" in lower ||
            "developer_error" in lower ||
            "api_exception: 10" in lower ||
            "status code: 10" in lower
    val looksLikeMissingProvider =
        "provider_configuration" in lower ||
            "no provider dependencies" in lower ||
            "play services" in lower
    val hint = when {
        looksLikeMissingProvider ->
            "O Google Play Services deste aparelho não expõe o Credential Manager (comum no Retroid Pocket 5 / Android 13 desatualizado). Atualize o Google Play Services na Play Store; no Retroid, verifique também Configurações > Handheld Settings > Google > Register Google Services e reinicie."
        looksLikeShaOrOauth ->
            "Possível diferença de assinatura SHA-1 entre este APK e o Firebase."
        else -> null
    }
    return buildString {
        if (hint != null) {
            append(hint)
            append("\n")
        }
        append("Detalhe: ")
        append(rawDetail.ifBlank { "sem mensagem do Google Play Services" })
        if (!sha1.isNullOrBlank()) {
            append("\nSHA-1 do APK: ")
            append(sha1)
        }
    }
}

fun firebaseUnavailableReason(context: Context): String? {
    if (!BuildConfig.HAS_GOOGLE_SERVICES) {
        return "Modo offline: este APK foi compilado sem app/google-services.json. No GitHub, envie o arquivo app/google-services.json ou configure o secret GOOGLE_SERVICES_JSON."
    }
    val appCtx = context.applicationContext ?: context
    val initialized = runCatching {
        FirebaseApp.getApps(appCtx).isNotEmpty() || FirebaseApp.initializeApp(appCtx) != null
    }.getOrDefault(false)
    if (!initialized) {
        return "Não foi possível inicializar o Firebase neste dispositivo."
    }
    val clientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrDefault("")
    if (clientId.isBlank()) {
        return "Configuração OAuth do Google ausente (default_web_client_id vazio em google-services.json)."
    }
    return null
}

fun isFirebaseAvailable(context: Context): Boolean =
    firebaseUnavailableReason(context) == null

fun safeFirebaseAuth(context: Context): FirebaseAuth? =
    if (!isFirebaseAvailable(context)) null else runCatching { Firebase.auth }.getOrNull()

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val auth = safeFirebaseAuth(context) ?: run {
        onUnauthenticated()
        return
    }
    if (auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    if (clientId.isBlank()) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {}
) {
    val auth = safeFirebaseAuth(context) ?: run {
        onAuthError("Login com Google indisponível neste build (modo offline).")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("Não foi possível abrir o login do Google sem uma Activity.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Configuração do Google Sign-In ausente (default_web_client_id).")
        return
    }
    if (clientId.isBlank()) {
        onAuthError("Configuração do Google Sign-In ausente (google-services.json).")
        return
    }
    val sha1 = getAppSigningSha1(context)
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        val idToken = try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GoogleIdTokenCredential.createFrom(cred.data).idToken
            } else {
                onAuthError(
                    "Tipo de credencial inesperado (${cred.type})." +
                        (sha1?.let { "\nSHA-1 do APK: $it" } ?: "")
                )
                return@launch
            }
        } catch (e: GetCredentialCancellationException) {
            val rawMsg = e.errorMessage?.toString() ?: e.message.orEmpty()
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: type=${e.type}, msg=$rawMsg, sha1=$sha1", e)
            val detail = formatGoogleSignInHint("[cancelado] ${e.type}: $rawMsg", sha1)
            onAuthCancelled("O login Google foi cancelado ou recusado pelo aparelho.\n$detail")
            return@launch
        } catch (e: NoCredentialException) {
            val rawMsg = e.errorMessage?.toString() ?: e.message.orEmpty()
            Log.e("Auth", "Google Sign-In no credential: type=${e.type}, msg=$rawMsg, sha1=$sha1", e)
            onAuthError(
                "Nenhuma conta Google disponível para este APK.\n" +
                    formatGoogleSignInHint("${e.type}: $rawMsg", sha1)
            )
            return@launch
        } catch (e: GetCredentialProviderConfigurationException) {
            val rawMsg = e.errorMessage?.toString() ?: e.message.orEmpty()
            Log.w("Auth", "Credential Manager provider unavailable (trying Google OAuth web fallback): type=${e.type}, msg=$rawMsg", e)
            try {
                val pending = auth.pendingAuthResult
                if (pending != null) {
                    pending.await()
                } else {
                    val provider = OAuthProvider.newBuilder("google.com")
                        .setScopes(listOf("email", "profile"))
                        .build()
                    auth.startActivityForSignInWithProvider(activity, provider).await()
                }
                onAuthSuccess()
            } catch (fe: CancellationException) {
                throw fe
            } catch (fe: FirebaseAuthException) {
                Log.e("Auth", "Google OAuth web fallback failed: code=${fe.errorCode}, msg=${fe.message}", fe)
                if (fe.errorCode == "ERROR_WEB_CONTEXT_CANCELED") {
                    onAuthCancelled("O login Google foi cancelado pelo usuário.")
                } else {
                    onAuthError(
                        "Este aparelho não suporta o login nativo do Google (Credential Manager) e o login pelo navegador falhou.\n" +
                            formatGoogleSignInHint("${e.type}: $rawMsg | [${fe.errorCode}] ${fe.localizedMessage ?: fe.message.orEmpty()}", sha1)
                    )
                }
            } catch (fe: Exception) {
                Log.e("Auth", "Google OAuth web fallback unexpected error", fe)
                onAuthError(
                    "Este aparelho não suporta o login nativo do Google (Credential Manager) e o login pelo navegador falhou.\n" +
                        formatGoogleSignInHint("${e.type}: $rawMsg | ${fe.localizedMessage ?: fe::class.java.simpleName}", sha1)
                )
            }
            return@launch
        } catch (e: GetCredentialException) {
            val rawMsg = e.errorMessage?.toString() ?: e.message.orEmpty()
            Log.e("Auth", "Google Sign-In credential error: type=${e.type}, msg=$rawMsg, sha1=$sha1", e)
            onAuthError(
                "Falha ao obter credencial do Google.\n" +
                    formatGoogleSignInHint("${e.type}: $rawMsg", sha1)
            )
            return@launch
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In unexpected picker error, sha1=$sha1", e)
            onAuthError(
                "Falha inesperada ao abrir o login Google.\n" +
                    formatGoogleSignInHint(e.localizedMessage ?: e::class.java.simpleName, sha1)
            )
            return@launch
        }

        try {
            auth.signInWithCredential(
                GoogleAuthProvider.getCredential(idToken, null)
            ).await()
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            Log.e("Auth", "Firebase Auth rejected Google credential: code=${e.errorCode}, msg=${e.message}, sha1=$sha1", e)
            onAuthError(
                "O Firebase recusou o login Google.\n" +
                    formatGoogleSignInHint("[${e.errorCode}] ${e.localizedMessage ?: e.message.orEmpty()}", sha1)
            )
        } catch (e: Exception) {
            Log.e("Auth", "Firebase Auth failed after Google credential, sha1=$sha1", e)
            onAuthError(
                "Falha ao autenticar no Firebase.\n" +
                    formatGoogleSignInHint(e.localizedMessage ?: e::class.java.simpleName, sha1)
            )
        }
    }
}

fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
    context: Context? = null
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                val auth = if (context != null) {
                    safeFirebaseAuth(context)
                } else {
                    runCatching { Firebase.auth }.getOrNull()
                }
                runCatching { auth?.signOut() }
                onSignOutComplete()
            }
        }
    }
}
