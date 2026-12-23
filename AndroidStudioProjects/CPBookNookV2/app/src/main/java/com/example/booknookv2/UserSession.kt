package com.example.booknookv2

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences

/**
 * The logged-in user.
 *
 * The user id is saved to private SharedPreferences so the session survives Android killing the
 * process (before, every screen read id -1 after process death and saving a book crashed on the
 * foreign key). Only the numeric id is stored, not the username, and the file is excluded from
 * cloud backup and device transfer (see res/xml/backup_rules.xml and data_extraction_rules.xml).
 */
object UserSession {
    private const val PREFS = "BookNookSession"
    private const val KEY_USER_ID = "session_user_id"
    private const val KEY_BIOMETRIC_USER_ID = "biometric_user_id"
    private const val LEGACY_PREFS = "BookNookPrefs"
    private const val LEGACY_KEY_USERNAME = "last_logged_in_user"

    @Volatile
    var currentUser: User? = null
        private set

    @Volatile
    private var savedUserId: Int = -1

    private var prefs: SharedPreferences? = null

    /** Called once from BookNookApplication.onCreate. */
    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        savedUserId = p.getInt(KEY_USER_ID, -1)
        // Older builds kept the username in plain text here. Remove it.
        context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
            .edit().remove(LEGACY_KEY_USERNAME).apply()
    }

    val currentUserId: Int
        get() = currentUser?.id ?: savedUserId

    fun isLoggedIn(): Boolean = currentUserId > 0

    fun login(user: User) {
        currentUser = user
        savedUserId = user.id
        prefs?.edit()
            ?.putInt(KEY_USER_ID, user.id)
            ?.putInt(KEY_BIOMETRIC_USER_ID, user.id)
            ?.apply()
    }

    /** Fills in the User object after a restart, when only the saved id was known. */
    fun restore(user: User) {
        if (user.id == currentUserId) currentUser = user
    }

    /** The user who last logged in with a password on this device, or -1. Used by biometric login. */
    fun biometricUserId(): Int = prefs?.getInt(KEY_BIOMETRIC_USER_ID, -1) ?: -1

    fun logout() {
        currentUser = null
        savedUserId = -1
        prefs?.edit()?.remove(KEY_USER_ID)?.apply()
    }

    /** Ends a session whose user no longer exists, for example after the database was reset. */
    fun forget() {
        logout()
        prefs?.edit()?.remove(KEY_BIOMETRIC_USER_ID)?.apply()
    }
}

/**
 * Returns the logged-in user id, or sends the user to the login screen and finishes this
 * activity when there is none. Call at the top of onCreate in screens that need a user.
 */
fun Activity.requireUserIdOrLogin(): Int? {
    val id = UserSession.currentUserId
    if (id > 0) return id
    startActivity(
        Intent(this, LoginActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    )
    finish()
    return null
}
