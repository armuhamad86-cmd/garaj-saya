package com.garajsaya.app.sync

import android.content.SharedPreferences
import androidx.room.withTransaction
import com.garajsaya.app.data.AppDatabase
import com.garajsaya.app.data.Ids
import com.garajsaya.app.util.t
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Gives an access token for Drive without asking the user, or null when they must sign in again. */
interface TokenProvider {
    suspend fun token(email: String?): String?
    suspend fun invalidate(token: String)
}

/**
 * Syncs the database with one JSON file in the user's Google Drive app folder.
 * Download → merge (newest edit wins, deletions win over older edits) → upload if changed →
 * merge again with whatever changed locally in the meantime → save.
 */
class SyncManager(
    private val db: AppDatabase,
    private val prefs: SharedPreferences,
    private val drive: DriveApi,
    private val tokens: TokenProvider,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) {
    data class State(
        val email: String? = null,
        val lastSync: Long = 0,
        val syncing: Boolean = false,
        val error: String? = null,
        val needsSignIn: Boolean = false,
    ) { val connected get() = email != null }

    private val _state = MutableStateFlow(State(email = prefs.getString("email", null), lastSync = prefs.getLong("last", 0)))
    val state: StateFlow<State> = _state
    private val mutex = Mutex()
    private var pending: Job? = null

    /** Sync a little later (debounced), e.g. after each change or when the app opens. */
    fun schedule(delayMs: Long = 2500) {
        if (!_state.value.connected) return
        pending?.cancel()
        pending = scope.launch { delay(delayMs); syncNow() }
    }

    /** First sync for a (possibly different) account. */
    suspend fun connect(email: String): Boolean {
        if (prefs.getString("email", null) != email) prefs.edit().remove("fileId").putBoolean("reconciled", false).apply()
        prefs.edit().putString("email", email).apply()
        _state.value = State(email = email)
        return syncNow()
    }

    fun disconnect() {
        pending?.cancel()
        prefs.edit().clear().apply()
        _state.value = State()
    }

    suspend fun syncNow(): Boolean = mutex.withLock {
        val email = _state.value.email ?: return false
        _state.value = _state.value.copy(syncing = true, error = null)
        var token = tokens.token(email)
        var retried = false
        while (true) {
            if (token == null) { _state.value = _state.value.copy(syncing = false, needsSignIn = true); return false }
            try {
                val again = run(token)
                prefs.edit().putLong("last", now()).apply()
                _state.value = _state.value.copy(syncing = false, needsSignIn = false, lastSync = now())
                if (again) schedule(500)
                return true
            } catch (e: AuthException) {
                tokens.invalidate(token)
                if (retried) { _state.value = _state.value.copy(syncing = false, needsSignIn = true); return false }
                retried = true; token = tokens.token(email)
            } catch (e: Exception) {
                val msg = if (e is java.io.IOException && e.message?.startsWith("Drive") != true) t("Tiada sambungan internet", "No internet connection") else (e.message ?: e.toString())
                _state.value = _state.value.copy(syncing = false, error = msg)
                return false
            }
        }
        @Suppress("UNREACHABLE_CODE") false
    }

    /** One sync round. Returns true when local changes arrived meanwhile and another round is needed. */
    private suspend fun run(token: String): Boolean {
        var fileId = prefs.getString("fileId", null) ?: drive.find(token)
        var remote = SyncData()
        if (fileId != null) {
            val text = try { drive.download(token, fileId) } catch (e: NotFoundException) {
                fileId = drive.find(token); fileId?.let { drive.download(token, it) }
            }
            if (text != null) remote = SyncCodec.decodeFile(text)
        }
        if (!prefs.getBoolean("reconciled", false)) db.withTransaction {
            SyncCodec.write(db, SyncMerge.reconcileIds(SyncCodec.read(db), remote, Ids::new))
        }
        val merged = SyncMerge.merge(SyncCodec.read(db), remote)
        if (fileId == null || !merged.sameAs(SyncMerge.merge(remote, remote)))
            fileId = drive.upload(token, fileId, SyncCodec.encodeFile(merged, now()))
        prefs.edit().putString("fileId", fileId).putBoolean("reconciled", true).apply()
        return db.withTransaction {
            val current = SyncCodec.read(db)                 // includes edits made while we were online
            val final = SyncMerge.merge(current, merged)
            if (!final.sameAs(current)) SyncCodec.write(db, final)
            !final.sameAs(merged)
        }
    }
}
