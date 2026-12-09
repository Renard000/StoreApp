package com.example.store_app.views.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.R
import com.example.store_app.models.ApiResult
import com.example.store_app.models.AuthExtrasRepository
import com.example.store_app.models.Repositories
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// =====================================================================
// Contrôleur
// =====================================================================
@Immutable
data class VerifyEmailUiState(
    val code: String = "",
    val verifying: Boolean = false,
    val resendIn: Int = 60,
    val sending: Boolean = false,
    val error: String? = null,
    val info: String? = null,
)

class VerifyEmailController(private val repo: AuthExtrasRepository) : ViewModel() {
    private val _state = MutableStateFlow(VerifyEmailUiState())
    val state = _state.asStateFlow()
    private val _verified = Channel<Unit>(Channel.BUFFERED)
    val verified = _verified.receiveAsFlow()
    /** Secousse du champ quand le code est faux. */
    private val _shake = Channel<Unit>(Channel.BUFFERED)
    val shake = _shake.receiveAsFlow()
    private var timer: Job? = null

    init { startCountdown(60) }

    fun onCode(value: String) {
        val digits = value.filter(Char::isDigit).take(6)
        _state.update { it.copy(code = digits, error = null) }
        if (digits.length == 6) verify() // validation automatique au 6ᵉ chiffre
    }

    fun verify() {
        val s = _state.value
        if (s.code.length != 6 || s.verifying) return
        _state.update { it.copy(verifying = true, error = null) }
        viewModelScope.launch {
            when (val r = repo.verify(s.code)) {
                is ApiResult.Success -> if (r.data) _verified.send(Unit)
                is ApiResult.Failure -> {
                    _state.update { it.copy(verifying = false, code = "", error = r.message) }
                    _shake.send(Unit)
                    return@launch
                }
            }
            _state.update { it.copy(verifying = false) }
        }
    }

    fun resend() {
        if (_state.value.resendIn > 0 || _state.value.sending) return
        _state.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            when (val r = repo.sendCode()) {
                is ApiResult.Success -> {
                    if (r.data.verified) { _verified.send(Unit); return@launch }
                    _state.update { it.copy(sending = false, info = "Nouveau code envoyé.") }
                    startCountdown(r.data.resendIn)
                }
                is ApiResult.Failure -> _state.update { it.copy(sending = false, error = r.message) }
            }
        }
    }

    private fun startCountdown(seconds: Int) {
        timer?.cancel()
        timer = viewModelScope.launch {
            for (s in seconds downTo 0) { _state.update { it.copy(resendIn = s) }; delay(1000) }
        }
    }

    companion object { val Factory = viewModelFactory { initializer { VerifyEmailController(Repositories.authExtras) } } }
}

// =====================================================================
// Écran
// =====================================================================
/**
 * Vérification du courriel : 6 cases, validation automatique, renvoi après 60 s,
 * secousse si le code est faux. Affiché après l'inscription tant que l'adresse n'est pas confirmée.
 */
@Composable
fun VerifyEmailRoute(
    email: String,
    onVerified: () -> Unit,
    onSignOut: () -> Unit,
    controller: VerifyEmailController = viewModel(factory = VerifyEmailController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(controller) { controller.verified.collect { onVerified() } }
    LaunchedEffect(controller) {
        controller.shake.collect {
            for (x in listOf(18f, -14f, 10f, -6f, 0f)) shake.animateTo(x, tween(60))
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(24.dp),
        ) {
            Spacer(Modifier.height(48.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(96.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF6A5AF9), Color(0xFF9B8CFF)))),
            ) { Icon(Icons.Filled.Email, null, tint = Color.White, modifier = Modifier.size(44.dp)) }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.verify_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.verify_message, email), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))

            // Un seul champ invisible, affiché en 6 cases : collage d'un code et remplissage automatique fonctionnent.
            BasicTextField(
                value = state.code,
                onValueChange = controller::onCode,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.focusRequester(focus).offset { IntOffset(shake.value.roundToInt(), 0) },
                decorationBox = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(6) { i ->
                            val char = state.code.getOrNull(i)
                            val active = i == state.code.length
                            val color = when {
                                state.error != null -> MaterialTheme.colorScheme.error
                                active || char != null -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.width(46.dp).height(56.dp).clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(BorderStroke(if (active) 2.dp else 1.dp, color), RoundedCornerShape(14.dp)),
                            ) { Text(char?.toString() ?: "", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                },
            )
            Spacer(Modifier.height(12.dp))
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
            state.info?.let { if (state.error == null) Text(it, color = Color(0xFF00A884), style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(24.dp))
            Button(onClick = controller::verify, enabled = state.code.length == 6 && !state.verifying, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(54.dp)) {
                if (state.verifying) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text(stringResource(R.string.verify_button))
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = controller::resend, enabled = state.resendIn == 0 && !state.sending) {
                Text(if (state.resendIn > 0) stringResource(R.string.verify_resend_in, state.resendIn) else stringResource(R.string.verify_resend))
            }
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.verify_spam_hint), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            TextButton(onClick = onSignOut) { Text(stringResource(R.string.verify_other_account)) }
        }
    }
}
