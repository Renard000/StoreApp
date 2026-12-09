package com.example.store_app.views.screens.marketplace

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.marketplace.ApplicationUiState
import com.example.store_app.controllers.marketplace.VendorApplicationController
import com.example.store_app.models.ApplicationStatus
import com.example.store_app.models.VendorApplication
import com.example.store_app.views.components.HistoryTimeline
import com.example.store_app.views.components.InlineError
import com.example.store_app.views.components.RemoteImage
import com.example.store_app.views.components.StatusPill
import com.example.store_app.views.components.statusStyle

/**
 * « Devenir vendeur » : un dossier en 4 étapes, puis le SUIVI jusqu'au verdict
 * (déposé → en examen → compléments éventuels → approuvé / refusé avec raison).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorApplicationRoute(
    onBack: () -> Unit,
    onOpenVendorSpace: () -> Unit,
    controller: VendorApplicationController = viewModel(factory = VendorApplicationController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LifecycleResumeEffect(controller) { controller.load(); onPauseOrDispose { } }
    LaunchedEffect(controller) { controller.messages.collect { snackbar.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (state.editing) R.string.application_form_title else R.string.application_title)) },
                navigationIcon = { IconButton(onClick = if (state.editing && state.application != null) controller::cancelEditing else onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.error != null && state.application == null && !state.editing -> InlineError(state.error!!, controller::load, Modifier.padding(16.dp))
                state.editing -> Wizard(state, controller)
                state.application != null -> StatusView(state.application!!, controller, onOpenVendorSpace)
            }
        }
    }
}

// --------------------------------------------------------------------- Suivi
@Composable
private fun StatusView(app: VendorApplication, controller: VendorApplicationController, onOpenVendorSpace: () -> Unit) {
    val (label, color) = statusStyle(app.status.api)
    // Barre de progression : 1 déposé, 2 examen, 3 verdict.
    val stage = when (app.status) {
        ApplicationStatus.SUBMITTED -> 1; ApplicationStatus.UNDER_REVIEW, ApplicationStatus.NEEDS_INFO -> 2; else -> 3
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(shape = RoundedCornerShape(24.dp), color = color.copy(alpha = 0.12f)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text(app.form.storeName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                StatusPill(app.status.api)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(R.string.application_stage_sent, R.string.application_stage_review, R.string.application_stage_verdict).forEachIndexed { i, res ->
                        Column(Modifier.weight(1f)) {
                            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(if (i < stage) color else MaterialTheme.colorScheme.outlineVariant))
                            Text(stringResource(res), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(when (app.status) {
                        ApplicationStatus.SUBMITTED -> R.string.application_msg_submitted
                        ApplicationStatus.UNDER_REVIEW -> R.string.application_msg_review
                        ApplicationStatus.NEEDS_INFO -> R.string.application_msg_needs_info
                        ApplicationStatus.APPROVED -> R.string.application_msg_approved
                        ApplicationStatus.REJECTED -> R.string.application_msg_rejected
                        ApplicationStatus.WITHDRAWN -> R.string.application_msg_withdrawn
                    }),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        if (app.status == ApplicationStatus.NEEDS_INFO && app.missing.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFFF39C12).copy(alpha = 0.12f)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, null, tint = Color(0xFFF39C12)); Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.application_missing), fontWeight = FontWeight.Bold)
                    }
                    app.missing.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
                }
            }
        }
        if (app.status == ApplicationStatus.REJECTED && app.decisionReason.isNotBlank()) {
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.errorContainer) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(stringResource(R.string.application_reason), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                    Text(app.decisionReason, color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }

        when (app.status) {
            ApplicationStatus.NEEDS_INFO -> Button(onClick = controller::startEditing, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.application_complete)) }
            ApplicationStatus.APPROVED -> Button(onClick = onOpenVendorSpace, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.vendor_space)) }
            ApplicationStatus.REJECTED, ApplicationStatus.WITHDRAWN -> Button(onClick = controller::startNew, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.application_new)) }
            else -> Unit
        }
        if (app.status.isOpen) OutlinedButton(onClick = controller::withdraw, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.application_withdraw)) }

        Text(stringResource(R.string.application_history), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        HistoryTimeline(app.history.reversed())
    }
}

// --------------------------------------------------------------------- Formulaire en 4 étapes
@Composable
private fun Wizard(state: ApplicationUiState, controller: VendorApplicationController) {
    val titles = listOf(R.string.application_step_store, R.string.application_step_identity, R.string.application_step_documents, R.string.application_step_confirm)
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.application_step_x, state.step + 1, titles.size) + " · " + stringResource(titles[state.step]),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            LinearProgressIndicator(progress = { (state.step + 1) / titles.size.toFloat() }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(CircleShape))
        }
        AnimatedContent(
            targetState = state.step,
            transitionSpec = { (slideInHorizontally { if (targetState > initialState) it else -it }) togetherWith slideOutHorizontally { if (targetState > initialState) -it else it } },
            label = "step",
            modifier = Modifier.weight(1f),
        ) { step ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (step) {
                    0 -> StoreStep(state, controller)
                    1 -> IdentityStep(state, controller)
                    2 -> DocumentsStep(state, controller)
                    else -> ConfirmStep(state, controller)
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
        Surface(shadowElevation = 10.dp, color = MaterialTheme.colorScheme.surface) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.step > 0) OutlinedButton(onClick = controller::back, modifier = Modifier.weight(1f).height(52.dp)) { Text(stringResource(R.string.application_previous)) }
                Button(onClick = controller::next, enabled = !state.saving && state.uploading == null, modifier = Modifier.weight(1f).height(52.dp)) {
                    if (state.saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Text(stringResource(if (state.step == VendorApplicationController.LAST_STEP) R.string.application_send else R.string.application_next))
                }
            }
        }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: Int, error: Boolean, keyboard: KeyboardType = KeyboardType.Text, lines: Int = 1, supporting: String? = null) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(stringResource(label)) }, isError = error,
        singleLine = lines == 1, minLines = lines, keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        supportingText = supporting?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoreStep(state: ApplicationUiState, c: VendorApplicationController) {
    val f = state.form; val e = state.fieldErrors
    Field(f.storeName, { v -> c.edit { it.copy(storeName = v.take(60)) } }, R.string.vendor_store_name, "storeName" in e)
    Field(f.description, { v -> c.edit { it.copy(description = v.take(500)) } }, R.string.application_description, "description" in e, lines = 4, supporting = "${f.description.length}/500 · 20 min.")
    Text(stringResource(R.string.application_categories), style = MaterialTheme.typography.titleSmall,
        color = if ("categories" in e) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.categories.forEach { cat ->
            val selected = cat.name in f.categories
            FilterChip(selected = selected, label = { Text(cat.name) }, onClick = {
                c.edit { it.copy(categories = if (selected) it.categories - cat.name else it.categories + cat.name) }
            })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IdentityStep(state: ApplicationUiState, c: VendorApplicationController) {
    val f = state.form; val e = state.fieldErrors
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf("individual" to R.string.application_individual, "company" to R.string.application_company).forEachIndexed { i, (v, res) ->
            SegmentedButton(selected = f.businessType == v, onClick = { c.edit { it.copy(businessType = v) } }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(stringResource(res)) }
        }
    }
    Field(f.legalName, { v -> c.edit { it.copy(legalName = v) } }, if (f.businessType == "company") R.string.application_company_name else R.string.application_legal_name, "legalName" in e)
    if (f.businessType == "company") Field(f.businessNumber, { v -> c.edit { it.copy(businessNumber = v) } }, R.string.application_business_number, "businessNumber" in e)
    Field(f.phone, { v -> c.edit { it.copy(phone = v) } }, R.string.application_phone, "phone" in e, KeyboardType.Phone)
    Field(f.line1, { v -> c.edit { it.copy(line1 = v) } }, R.string.application_address, "line1" in e)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f)) { Field(f.city, { v -> c.edit { it.copy(city = v) } }, R.string.profile_city, "city" in e) }
        Box(Modifier.weight(1f)) { Field(f.postalCode, { v -> c.edit { it.copy(postalCode = v.uppercase()) } }, R.string.application_postal_code, "postalCode" in e) }
    }
    Field(f.state, { v -> c.edit { it.copy(state = v) } }, R.string.profile_state, false)
}

@Composable
private fun DocumentsStep(state: ApplicationUiState, c: VendorApplicationController) {
    val f = state.form; val e = state.fieldErrors
    Text(stringResource(R.string.application_documents_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    DocumentSlot("identity", R.string.application_doc_identity, f.identityDoc, "identity" in e, state.uploading, c)
    DocumentSlot("address", R.string.application_doc_address, f.addressDoc, "address" in e, state.uploading, c)
    if (f.businessType == "company") DocumentSlot("registration", R.string.application_doc_registration, f.registrationDoc, "registration" in e, state.uploading, c)
}

@Composable
private fun DocumentSlot(slot: String, label: Int, ref: String, error: Boolean, uploading: String?, c: VendorApplicationController) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) c.onDocumentPicked(slot, uri, context.contentResolver)
    }
    val borderColor = when { error -> MaterialTheme.colorScheme.error; ref.isNotBlank() -> Color(0xFF00A884); else -> MaterialTheme.colorScheme.outline }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(BorderStroke(1.5.dp, borderColor), RoundedCornerShape(16.dp))
            .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.padding(12.dp),
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            when {
                uploading == slot -> CircularProgressIndicator(Modifier.size(24.dp))
                ref.isNotBlank() -> RemoteImage(if (ref.startsWith("/")) com.example.store_app.BuildConfig.BASE_URL.trimEnd('/') + ref else ref, null, Modifier.size(64.dp), ContentScale.Crop)
                else -> Icon(com.example.store_app.views.components.AppIcons.PhotoCamera, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(if (ref.isBlank()) R.string.application_doc_tap else R.string.application_doc_replace), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (ref.isNotBlank()) Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF00A884))
    }
}

@Composable
private fun ConfirmStep(state: ApplicationUiState, c: VendorApplicationController) {
    val f = state.form
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(f.storeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(f.description, style = MaterialTheme.typography.bodySmall)
            Text("${f.legalName} · ${f.phone}", style = MaterialTheme.typography.bodySmall)
            Text(listOf(f.line1, f.city, f.postalCode, f.state).filter(String::isNotBlank).joinToString(", "), style = MaterialTheme.typography.bodySmall)
            Text(f.categories.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
    Text(stringResource(R.string.application_terms_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { c.edit { it.copy(acceptTerms = !it.acceptTerms) } }) {
        Checkbox(checked = f.acceptTerms, onCheckedChange = { v -> c.edit { it.copy(acceptTerms = v) } })
        Text(stringResource(R.string.application_accept_terms),
            color = if ("terms" in state.fieldErrors) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    }
}

