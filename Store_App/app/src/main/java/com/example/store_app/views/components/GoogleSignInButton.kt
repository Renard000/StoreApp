package com.example.store_app.views.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.store_app.BuildConfig
import com.example.store_app.R
import com.example.store_app.models.ApiResult
import com.example.store_app.models.Repositories
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch

/**
 * « Continuer avec Google » (Credential Manager, API recommandée par Android).
 * Le jeton obtenu est vérifié PAR LE SERVEUR, qui connecte le compte ou en crée un nouveau.
 * À placer dans l'écran de connexion : GoogleSignInButton(onSignedIn = onAuthenticated, onError = { … })
 */
@Composable
fun GoogleSignInButton(
    onSignedIn: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    val genericError = stringResource(R.string.google_error)

    OutlinedButton(
        onClick = {
            if (loading) return@OutlinedButton
            loading = true
            scope.launch {
                when (val token = requestGoogleIdToken(context)) {
                    null -> Unit // annulé par l'utilisateur
                    "" -> onError(genericError)
                    else -> when (val r = Repositories.authExtras.signInWithGoogle(token)) {
                        is ApiResult.Success -> onSignedIn()
                        is ApiResult.Failure -> onError(r.message)
                    }
                }
                loading = false
            }
        },
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth().height(54.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else GoogleLogo(Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.google_continue), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** null = annulé ; "" = erreur ; sinon le jeton d'identité Google. */
private suspend fun requestGoogleIdToken(context: Context): String? = try {
    val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val result = CredentialManager.create(context).getCredential(context, request)
    GoogleIdTokenCredential.createFrom(result.credential.data).idToken
} catch (_: GetCredentialCancellationException) {
    null
} catch (_: NoCredentialException) {
    ""
} catch (e: Exception) {
    ""
}

/** Le « G » multicolore, dessiné (pas d'image à ajouter). */
@Composable
private fun GoogleLogo(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.22f
        val inset = stroke / 2
        val arc = Size(size.width - stroke, size.height - stroke)
        val tl = Offset(inset, inset)
        drawArc(Color(0xFFEA4335), -150f, 105f, false, tl, arc, style = Stroke(stroke))
        drawArc(Color(0xFFFBBC05), 150f, 60f, false, tl, arc, style = Stroke(stroke))
        drawArc(Color(0xFF34A853), 45f, 105f, false, tl, arc, style = Stroke(stroke))
        drawArc(Color(0xFF4285F4), -45f, 90f, false, tl, arc, style = Stroke(stroke))
        drawRect(Color(0xFF4285F4), Offset(size.width / 2, size.height / 2 - stroke / 2), Size(size.width / 2 - inset / 2, stroke))
    }
}
