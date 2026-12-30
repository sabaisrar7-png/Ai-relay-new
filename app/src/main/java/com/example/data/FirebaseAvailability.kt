package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser

private const val TAG = "FirebaseAvailability"

/**
 * Safely detects whether this APK was built with a user's own Firebase configuration
 * (google-services.json + firebase_applet_config.xml) so open-source forks launch
 * cleanly into local mode without crashing or forcing login.
 */
object FirebaseAvailability {

    fun isConfigured(context: Context): Boolean {
        val appContext = context.applicationContext
        return try {
            val dbResId = appContext.resources.getIdentifier(
                "firestore_database_id",
                "string",
                appContext.packageName
            )
            val hasDbId = dbResId != 0 && appContext.getString(dbResId).isNotBlank()
            val googleAppIdRes = appContext.resources.getIdentifier(
                "google_app_id",
                "string",
                appContext.packageName
            )
            val hasGoogleAppId = googleAppIdRes != 0 && appContext.getString(googleAppIdRes).isNotBlank()

            if (!hasGoogleAppId) {
                return false
            }
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            val initialized = FirebaseApp.getApps(appContext).isNotEmpty()
            initialized && (hasDbId || hasGoogleAppId)
        } catch (e: Exception) {
            Log.w(TAG, "Firebase not configured in this build: ${e.message}")
            false
        }
    }

    fun hasFirestoreDatabaseId(context: Context): Boolean {
        val appContext = context.applicationContext
        val dbResId = appContext.resources.getIdentifier(
            "firestore_database_id",
            "string",
            appContext.packageName
        )
        return dbResId != 0 && appContext.getString(dbResId).isNotBlank()
    }

    fun hasGoogleSignInClientId(context: Context): Boolean {
        val appContext = context.applicationContext
        val resId = appContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            appContext.packageName
        )
        return resId != 0 && appContext.getString(resId).isNotBlank()
    }

    fun safeAuthOrNull(isConfigured: Boolean): FirebaseAuth? {
        if (!isConfigured) return null
        return try {
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            Log.w(TAG, "FirebaseAuth unavailable: ${e.message}")
            null
        }
    }

    fun currentUserOrNull(isConfigured: Boolean): FirebaseUser? =
        safeAuthOrNull(isConfigured)?.currentUser
}
