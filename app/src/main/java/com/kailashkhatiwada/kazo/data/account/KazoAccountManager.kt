package com.kailashkhatiwada.kazo.data.account

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.kailashkhatiwada.kazo.data.db.AppDatabase
import com.kailashkhatiwada.kazo.data.local.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Manages Kazo Ecosystem user identity, Google Sign-In with Drive appDataFolder scope,
 * and zero-backend Google Drive library sync.
 */
object KazoAccountManager {
    private const val TAG = "KazoAccountManager"
    const val GOOGLE_WEB_CLIENT_ID = "REPLACE_WITH_YOUR_GOOGLE_WEB_CLIENT_ID.apps.googleusercontent.com"
    val DRIVE_APPDATA_SCOPE = Scope("https://www.googleapis.com/auth/drive.appdata")

    /**
     * Build GoogleSignInClient requesting email, profile, and drive.appdata scope.
     */
    fun getGoogleSignInClient(context: Context): GoogleSignInClient {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
            .requestScopes(DRIVE_APPDATA_SCOPE)
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    /**
     * Process Activity result from Google Sign-In intent.
     */
    suspend fun handleSignInResult(
        intent: Intent?,
        context: Context,
        settingsDataStore: SettingsDataStore
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(intent)
            val account = task.getResult(ApiException::class.java)

            val email = account.email ?: return@withContext Result.failure(Exception("Google Account email not available"))
            val displayName = account.displayName ?: email
            val photoUrl = account.photoUrl?.toString()
            val idToken = account.idToken

            settingsDataStore.saveKazoAccount(
                id = email,
                email = email,
                name = displayName,
                picture = photoUrl,
                idToken = idToken ?: ""
            )

            // Trigger initial sync to pull down existing cloud backup
            val app = context.applicationContext as? com.kailashkhatiwada.kazo.KazoApplication
            if (app != null) {
                GoogleDriveSyncManager.sync(context, settingsDataStore, app.database)
            }

            Result.success(displayName)
        } catch (e: ApiException) {
            Log.e(TAG, "Google Sign-In ApiException: code ${e.statusCode}", e)
            val msg = when (e.statusCode) {
                12501 -> "Sign-in cancelled"
                12500 -> "Sign-in configuration error. Check SHA-1 in Google Cloud Console."
                10 -> "Developer configuration error. Check Google Cloud Console setup."
                else -> "Google sign-in error (${e.statusCode})"
            }
            Result.failure(Exception(msg))
        } catch (e: Exception) {
            Log.e(TAG, "Sign in failed", e)
            Result.failure(e)
        }
    }

    /**
     * Sign out of Google and clear local Kazo account credentials.
     */
    suspend fun signOut(
        context: Context,
        settingsDataStore: SettingsDataStore
    ) = withContext(Dispatchers.IO) {
        try {
            getGoogleSignInClient(context).signOut()
        } catch (e: Exception) {
            Log.w(TAG, "Error signing out of Google client", e)
        }
        settingsDataStore.clearKazoAccount()
    }

    /**
     * Perform sync with Google Drive appDataFolder.
     */
    suspend fun syncWithDrive(
        context: Context,
        settingsDataStore: SettingsDataStore,
        database: AppDatabase
    ): Result<String> {
        return GoogleDriveSyncManager.sync(context, settingsDataStore, database)
    }

    /**
     * Schedule a debounced background sync when favorites or playlists are modified.
     * Respects user's auto-sync preference and requires active Google Drive account.
     */
    fun scheduleAutoSync(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            val app = context.applicationContext as? com.kailashkhatiwada.kazo.KazoApplication ?: return@launch
            val enabled = app.settingsDataStore.kazoAutoSyncEnabled.first()
            val email = app.settingsDataStore.kazoUserEmail.first()
            if (enabled && !email.isNullOrBlank()) {
                KazoDriveSyncWorker.scheduleDebouncedSync(context)
            }
        }
    }
}
