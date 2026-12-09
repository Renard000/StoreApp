package com.example.store_app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.store_app.models.ApiResult
import com.example.store_app.models.Repositories
import com.example.store_app.models.ThemeMode
import com.example.store_app.models.TokenHolder
import com.example.store_app.push.PushRegistrar
import com.example.store_app.push.PushRouter
import com.example.store_app.ui.theme.Store_AppTheme
import com.example.store_app.views.navigation.MainScaffold
import com.example.store_app.views.screens.AuthRoute
import com.example.store_app.views.screens.VerifyEmailRoute
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * État de la session :
 * UNKNOWN (lecture du disque) → SIGNED_OUT (connexion) → CHECKING (profil) → VERIFY (courriel à confirmer) → SIGNED_IN.
 */
private enum class Session { UNKNOWN, SIGNED_OUT, CHECKING, VERIFY, SIGNED_IN }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handlePushIntent(intent)
        setContent {
            val themeMode by Repositories.settings.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val scope = rememberCoroutineScope()

            Store_AppTheme(darkTheme = dark) {
                var session by rememberSaveable { mutableStateOf(Session.UNKNOWN) }
                var email by rememberSaveable { mutableStateOf("") }

                // 1. Au démarrage : y a-t-il un jeton enregistré ?
                LaunchedEffect(Unit) {
                    if (session != Session.UNKNOWN) return@LaunchedEffect
                    val token = Repositories.session.token.first()
                    TokenHolder.token = token
                    session = if (token.isNullOrBlank()) Session.SIGNED_OUT else Session.CHECKING
                }
                // 2. Connecté : le courriel est-il vérifié ? (hors ligne : on laisse entrer, le serveur protège ses routes)
                LaunchedEffect(session) {
                    if (session != Session.CHECKING) return@LaunchedEffect
                    session = when (val r = Repositories.account.getProfile()) {
                        is ApiResult.Success -> { email = r.data.email; if (r.data.emailVerified) Session.SIGNED_IN else Session.VERIFY }
                        is ApiResult.Failure -> Session.SIGNED_IN
                    }
                }
                // 3. Session ouverte : ce téléphone reçoit les notifications push du compte.
                LaunchedEffect(session) {
                    if (session == Session.SIGNED_IN) {
                        PushRegistrar.register()
                        com.example.store_app.models.remote.LiveNotifications.start() // notifications en temps réel
                    } else {
                        com.example.store_app.models.remote.LiveNotifications.stop()
                    }
                }

                // Android 13+ : demander l'autorisation d'afficher les notifications (une fois).
                val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
                LaunchedEffect(session) {
                    if (session == Session.SIGNED_IN && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                val signOut: () -> Unit = {
                    scope.launch {
                        PushRegistrar.unregister() // AVANT d'effacer le jeton : la requête doit être authentifiée
                        Repositories.session.clear()
                        session = Session.SIGNED_OUT
                    }
                }

                // Compte supprimé par l'admin pendant que l'app est ouverte → retour à la connexion.
                LaunchedEffect(Unit) {
                    com.example.store_app.models.remote.LiveNotifications.accountDeleted.collect {
                        Repositories.session.clear()
                        session = Session.SIGNED_OUT
                    }
                }

                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    AnimatedContent(targetState = session, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "session") { s ->
                        when (s) {
                            Session.UNKNOWN, Session.CHECKING -> Box(Modifier.fillMaxSize())
                            Session.SIGNED_OUT -> AuthRoute(onAuthenticated = { session = Session.CHECKING })
                            Session.VERIFY -> VerifyEmailRoute(email = email, onVerified = { session = Session.SIGNED_IN }, onSignOut = signOut)
                            Session.SIGNED_IN -> MainScaffold(onSignOut = signOut)
                        }
                    }
                }
            }
        }
    }

    override fun onStart() { super.onStart(); com.example.store_app.push.AppVisibility.foreground = true }
    override fun onStop() { super.onStop(); com.example.store_app.push.AppVisibility.foreground = false }

    /** App déjà ouverte et notification touchée. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handlePushIntent(intent)
    }

    /** Notification push touchée (app fermée : Android met les « data » du message dans les extras). */
    private fun handlePushIntent(intent: Intent?) {
        val extras = intent?.extras ?: return
        if (extras.getBoolean(PushRouter.EXTRA_FROM_PUSH) || extras.containsKey("notificationId")) PushRouter.request()
    }
}
