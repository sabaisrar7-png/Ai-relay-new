package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.data.FirebaseAvailability
import com.example.data.configureAppCheck
import com.example.ui.AppShell
import com.example.ui.theme.AiRelayTheme
import com.google.firebase.auth.FirebaseAuth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check only if this build includes a user's google-services.json
        val firebaseConfigured = FirebaseAvailability.isConfigured(this)
        if (firebaseConfigured) {
            configureAppCheck(this, intent)
        }

        // STEP 2: Enable matte-black edge-to-edge rendering
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            AiRelayTheme {
                AppContent(isFirebaseConfigured = firebaseConfigured)
            }
        }
    }
}

@Composable
private fun AppContent(isFirebaseConfigured: Boolean) {
    val context = LocalContext.current
    val auth = remember(isFirebaseConfigured) {
        FirebaseAvailability.safeAuthOrNull(isFirebaseConfigured)
    }
    var currentUser by remember(auth) { mutableStateOf(auth?.currentUser) }

    DisposableEffect(auth) {
        if (auth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                currentUser = firebaseAuth.currentUser
            }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener) }
        }
    }

    val user = currentUser
    val sessionKey = user?.uid ?: "local"
    val canSyncFirestore = isFirebaseConfigured && user != null && FirebaseAvailability.hasFirestoreDatabaseId(context)

    key(sessionKey) {
        AppShell(
            currentUserId = sessionKey,
            userEmail = user?.email,
            isFirebaseConfigured = isFirebaseConfigured,
            isSignedIn = user != null,
            canSyncFirestore = canSyncFirestore
        )
    }
}
