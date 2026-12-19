package com.garajsaya.app.sync

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Google sign-in for Drive using Google Play services. No client id is needed in the app:
 * Google matches the Android OAuth client by package name + signing certificate.
 */
class GoogleAuth(private val context: Context) : TokenProvider {
    private fun request(email: String?) = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(DriveApi.SCOPE)))
        .apply { if (email != null) setAccount(Account(email, "com.google")) }
        .build()

    /** Starts authorization. If [AuthorizationResult.hasResolution] the UI must launch its pendingIntent. */
    suspend fun authorize(email: String?): AuthorizationResult =
        Identity.getAuthorizationClient(context).authorize(request(email)).await()

    fun resultFrom(data: Intent?): AuthorizationResult =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)

    override suspend fun token(email: String?): String? = try {
        authorize(email).let { if (it.hasResolution()) null else it.accessToken }
    } catch (e: Exception) { null }

    override suspend fun invalidate(token: String) = withContext(Dispatchers.IO) {
        runCatching { GoogleAuthUtil.clearToken(context, token) }; Unit
    }
}
