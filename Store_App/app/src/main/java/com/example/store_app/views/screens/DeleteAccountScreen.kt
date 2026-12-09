package com.example.store_app.views.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.store_app.R
import com.example.store_app.models.ApiResult
import com.example.store_app.models.HistoryStep
import com.example.store_app.models.Repositories
import com.example.store_app.models.remote.DeletionStateDto
import com.example.store_app.views.components.HistoryTimeline
import com.example.store_app.views.components.InlineError
import kotlinx.coroutines.launch

/**
 * Supprimer mon compte (droit à l'effacement — Loi 25, LPRPDE, exigence Google Play).
 * Explique ce qui est effacé / conservé, confirme par mot de passe (ou « SUPPRIMER » pour un compte Google),
 * puis affiche le suivi de la demande, annulable tant qu'elle n'est pas traitée.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeleteAccountRoute(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<DeletionStateDto?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    val reasons = listOf(
        stringResource(R.string.delete_reason_unused), stringResource(R.string.delete_reason_privacy),
        stringResource(R.string.delete_reason_other_account), stringResource(R.string.delete_reason_other),
    )
    val load: () -> Unit = {
        scope.launch {
            when (val r = Repositories.authExtras.deletion()) {
                is ApiResult.Success -> { data = r.data; error = null }
                is ApiResult.Failure -> error = r.message
            }
        }
    }
    LaunchedEffect(Unit) { load() }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.delete_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val d = data
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                d == null && error == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                d == null -> InlineError(error!!, load, Modifier.padding(16.dp))
                d.request?.status == "pending" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFFF39C12).copy(alpha = 0.12f)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Text(stringResource(R.string.delete_pending_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.delete_pending_message), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (d.blockers.isNotEmpty()) Blockers(d.blockers)
                    HistoryTimeline(d.request.history.reversed().map { HistoryStep(if (it.status == "pending") "requested" else it.status, it.note, it.by, it.at) })
                    OutlinedButton(onClick = {
                        busy = true
                        scope.launch { (Repositories.authExtras.cancelDeletion() as? ApiResult.Success)?.let { data = it.data }; busy = false }
                    }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.delete_cancel)) }
                }
                else -> Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    d.request?.takeIf { it.status == "rejected" }?.let {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Text(stringResource(R.string.delete_previous_rejected, it.decisionNote), modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                    InfoCard(Icons.Filled.Delete, MaterialTheme.colorScheme.error, stringResource(R.string.delete_what_erased), stringResource(R.string.delete_what_erased_list))
                    InfoCard(Icons.Filled.CheckCircle, Color(0xFF00A884), stringResource(R.string.delete_what_kept), stringResource(R.string.delete_what_kept_list))
                    if (d.blockers.isNotEmpty()) Blockers(d.blockers)

                    Text(stringResource(R.string.delete_why), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        reasons.forEach { r -> FilterChip(selected = reason == r, onClick = { reason = r }, label = { Text(r) }) }
                    }
                    if (d.provider == "google") {
                        OutlinedTextField(secret, { secret = it }, label = { Text(stringResource(R.string.delete_type_confirm)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    } else {
                        OutlinedTextField(secret, { secret = it }, label = { Text(stringResource(R.string.delete_password)) }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button(
                        onClick = {
                            busy = true
                            scope.launch {
                                val google = d.provider == "google"
                                when (val r = Repositories.authExtras.requestDeletion(reason, if (google) null else secret, if (google) secret else null)) {
                                    is ApiResult.Success -> { data = r.data; error = null }
                                    is ApiResult.Failure -> error = r.message
                                }
                                busy = false
                            }
                        },
                        enabled = !busy && secret.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                    ) {
                        if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                        else Text(stringResource(R.string.delete_confirm))
                    }
                    Text(stringResource(R.string.delete_legal), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun InfoCard(icon: ImageVector, color: Color, title: String, body: String) {
    Surface(shape = RoundedCornerShape(18.dp), color = color.copy(alpha = 0.08f)) {
        Row(Modifier.fillMaxWidth().padding(14.dp)) {
            Icon(icon, null, tint = color)
            Spacer(Modifier.width(12.dp))
            Column { Text(title, fontWeight = FontWeight.Bold); Text(body, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun Blockers(list: List<String>) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.errorContainer) {
        Row(Modifier.fillMaxWidth().padding(14.dp)) {
            Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.delete_blockers, list.joinToString(", ")), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
        }
    }
}
