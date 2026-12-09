package com.example.store_app.views.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.AuthActions
import com.example.store_app.controllers.AuthController
import com.example.store_app.controllers.AuthEvent
import com.example.store_app.controllers.AuthField
import com.example.store_app.controllers.AuthMode
import com.example.store_app.controllers.AuthUiState
import com.example.store_app.models.User
import com.example.store_app.models.ValidationError
import com.example.store_app.ui.theme.Store_AppTheme
import com.example.store_app.views.components.AuroraBackground
import com.example.store_app.views.components.AuthIllustration
import com.example.store_app.views.components.AuthTextField
import com.example.store_app.views.components.GoogleSignInButton
import com.example.store_app.views.components.GradientButton
import com.example.store_app.models.Repositories
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Point d'entrée : relie le contrôleur à la vue.
 * Écoute l'état (cycle de vie respecté) et les événements ponctuels.
 */
@Composable
fun AuthRoute(
    onAuthenticated: (User) -> Unit,
    controller: AuthController = viewModel(factory = AuthController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val shake = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(controller) {
        controller.events.collect { event ->
            when (event) {
                is AuthEvent.Authenticated -> onAuthenticated(event.user)
                AuthEvent.AccountCreated -> haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                AuthEvent.InvalidForm -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    shake.shake()
                }
            }
        }
    }

    AuthScreen(
        state = state,
        actions = controller,
        shakeOffset = { shake.value },
        // Connexion Google réussie : la session est déjà enregistrée, on la relit pour obtenir l'utilisateur.
        onGoogleSignedIn = {
            scope.launch { Repositories.session.user.first()?.let(onAuthenticated) }
        },
    )
}

/** Vue sans état (stateless) : affiche l'état reçu et remonte les actions. */
@Composable
fun AuthScreen(
    state: AuthUiState,
    actions: AuthActions,
    shakeOffset: () -> Float,
    onGoogleSignedIn: () -> Unit = {},
) {
    AuroraBackground(Modifier.fillMaxSize()) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
        ) {
            if (maxWidth >= 600.dp) {
                // Tablette / paysage : illustration à gauche, formulaire à droite.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(48.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 48.dp),
                ) {
                    AuthHeader(state.mode, Modifier.weight(1f))
                    AuthForm(
                        state, actions, shakeOffset, onGoogleSignedIn,
                        Modifier
                            .weight(1f)
                            .widthIn(max = 440.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 24.dp),
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                    AuthHeader(state.mode)
                    Spacer(Modifier.height(24.dp))
                    AuthForm(state, actions, shakeOffset, onGoogleSignedIn, Modifier.widthIn(max = 480.dp))
                }
            }
        }
    }
}

@Composable
private fun AuthHeader(mode: AuthMode, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AuthIllustration()
        Spacer(Modifier.height(16.dp))
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                (fadeIn() + slideInVertically { it / 3 }) togetherWith (fadeOut() + slideOutVertically { -it / 3 })
            },
            label = "header",
        ) { current ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(
                        if (current == AuthMode.LOGIN) R.string.auth_login_title else R.string.auth_signup_title,
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        if (current == AuthMode.LOGIN) R.string.auth_login_subtitle else R.string.auth_signup_subtitle,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun AuthForm(
    state: AuthUiState,
    actions: AuthActions,
    shakeOffset: () -> Float,
    onGoogleSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val enabled = !state.isLoading
    var googleError by remember { mutableStateOf<String?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            // Secousse lue en phase de couche : aucune recomposition.
            .graphicsLayer { translationX = shakeOffset() },
    ) {

        // Bandeau de succès : visible après la création du compte.
        AnimatedVisibility(
            visible = state.accountCreated,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Text(
                text = stringResource(R.string.auth_account_created),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(12.dp),
            )
        }

        // Champ Nom complet : visible seulement en mode Inscription.
        AnimatedVisibility(
            visible = state.isSignUp,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            AuthTextField(
                value = state.fullName,
                onValueChange = actions::onFullNameChange,
                label = stringResource(R.string.auth_full_name),
                icon = Icons.Outlined.Person,
                error = state.visibleError(AuthField.FULL_NAME)?.message(),
                contentType = ContentType.PersonFullName,
                enabled = enabled,
                onImeAction = { focusManager.moveFocus(FocusDirection.Down) },
                onFocusLost = { actions.onFieldBlur(AuthField.FULL_NAME) },
            )
        }

        AuthTextField(
            value = state.email,
            onValueChange = actions::onEmailChange,
            label = stringResource(R.string.auth_email),
            icon = Icons.Outlined.Email,
            error = state.visibleError(AuthField.EMAIL)?.message(),
            contentType = if (state.isSignUp) ContentType.NewUsername else ContentType.Username,
            keyboardType = KeyboardType.Email,
            enabled = enabled,
            onImeAction = { focusManager.moveFocus(FocusDirection.Down) },
            onFocusLost = { actions.onFieldBlur(AuthField.EMAIL) },
        )

        AuthTextField(
            value = state.password,
            onValueChange = actions::onPasswordChange,
            label = stringResource(R.string.auth_password),
            icon = Icons.Outlined.Lock,
            error = state.visibleError(AuthField.PASSWORD)?.message(),
            contentType = if (state.isSignUp) ContentType.NewPassword else ContentType.Password,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            enabled = enabled,
            onImeAction = {
                focusManager.clearFocus()
                actions.onSubmit()
            },
            onFocusLost = { actions.onFieldBlur(AuthField.PASSWORD) },
            isPassword = true,
            passwordVisible = state.passwordVisible,
            onTogglePassword = actions::onTogglePasswordVisibility,
            toggleDescription = stringResource(
                if (state.passwordVisible) R.string.auth_hide_password else R.string.auth_show_password,
            ),
        )

        AnimatedVisibility(visible = !state.isSignUp) {
            TextButton(
                onClick = { /* TODO : écran « mot de passe oublié » */ },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(R.string.auth_forgot_password),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        AnimatedVisibility(
            visible = state.serverError != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Text(
                text = state.serverError.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(12.dp),
            )
        }

        Spacer(Modifier.height(12.dp))

        GradientButton(
            text = stringResource(if (state.isSignUp) R.string.auth_signup_cta else R.string.auth_login_cta),
            loading = state.isLoading,
            onClick = {
                focusManager.clearFocus()
                actions.onSubmit()
            },
        )

        // ----- « ou » + Continuer avec Google -----
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            HorizontalDivider(Modifier.weight(1f))
            Text(
                stringResource(R.string.auth_or),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            HorizontalDivider(Modifier.weight(1f))
        }
        GoogleSignInButton(
            onSignedIn = { googleError = null; onGoogleSignedIn() },
            onError = { googleError = it },
        )
        AnimatedVisibility(visible = googleError != null) {
            Text(
                text = googleError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                textAlign = TextAlign.Center,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            Text(
                stringResource(if (state.isSignUp) R.string.auth_have_account else R.string.auth_no_account),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = actions::onToggleMode, enabled = enabled) {
                Text(
                    stringResource(if (state.isSignUp) R.string.auth_login_link else R.string.auth_signup_link),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/** Traduction des erreurs du modèle en texte localisé (la vue gère l'affichage). */
@Composable
private fun ValidationError.message(): String = stringResource(
    when (this) {
        ValidationError.EMAIL_EMPTY -> R.string.error_email_empty
        ValidationError.EMAIL_INVALID -> R.string.error_email_invalid
        ValidationError.NAME_EMPTY -> R.string.error_name_empty
        ValidationError.NAME_TOO_SHORT -> R.string.error_name_short
        ValidationError.PASSWORD_EMPTY -> R.string.error_password_empty
        ValidationError.PASSWORD_TOO_SHORT -> R.string.error_password_short
        ValidationError.PASSWORD_WEAK -> R.string.error_password_weak
    },
)

/** Secousse horizontale courte (formulaire invalide). */
private suspend fun Animatable<Float, AnimationVector1D>.shake() {
    snapTo(0f)
    animateTo(
        targetValue = 0f,
        animationSpec = keyframes {
            durationMillis = 420
            -18f at 60
            16f at 120
            -12f at 180
            9f at 240
            -5f at 300
            2f at 360
        },
    )
}

// ---------- Aperçus Android Studio ----------

private object PreviewActions : AuthActions {
    override fun onFullNameChange(value: String) = Unit
    override fun onEmailChange(value: String) = Unit
    override fun onPasswordChange(value: String) = Unit
    override fun onFieldBlur(field: AuthField) = Unit
    override fun onTogglePasswordVisibility() = Unit
    override fun onToggleMode() = Unit
    override fun onSubmit() = Unit
}

@AuthPreviews
@Composable
private fun LoginPreview() = Store_AppTheme {
    AuthScreen(AuthUiState(), PreviewActions, shakeOffset = { 0f })
}

@AuthPreviews
@Composable
private fun SignUpPreview() = Store_AppTheme {
    AuthScreen(AuthUiState(mode = AuthMode.SIGN_UP), PreviewActions, shakeOffset = { 0f })
}