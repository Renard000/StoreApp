package com.example.store_app.views.screens

import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.CheckoutActions
import com.example.store_app.controllers.CheckoutController
import com.example.store_app.controllers.CheckoutEvent
import com.example.store_app.controllers.CheckoutUiState
import com.example.store_app.controllers.PaymentOutcome
import com.example.store_app.models.ShippingField
import com.example.store_app.views.components.Formatters
import com.example.store_app.views.components.PriceRow
import com.stripe.android.paymentsheet.PaymentSheet
import com.stripe.android.paymentsheet.PaymentSheetResult
import com.stripe.android.paymentsheet.rememberPaymentSheet

/**
 * Relie le contrôleur à la fiche de paiement Stripe.
 * Seul cet endroit connaît le SDK Stripe : le contrôleur reçoit un PaymentOutcome neutre.
 */
@Composable
fun CheckoutRoute(
    onBack: () -> Unit,
    onPaid: (orderId: String) -> Unit,
    controller: CheckoutController = viewModel(factory = CheckoutController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val currentOnPaid by rememberUpdatedState(onPaid)

    val paymentSheet = rememberPaymentSheet { result -> controller.onPaymentResult(result.toOutcome()) }
    val merchantName = stringResource(R.string.app_merchant_name)

    LaunchedEffect(controller) {
        controller.events.collect { event ->
            when (event) {
                is CheckoutEvent.PresentPayment -> paymentSheet.presentWithPaymentIntent(
                    paymentIntentClientSecret = event.clientSecret,
                    configuration = PaymentSheet.Configuration(merchantDisplayName = merchantName),
                )
                is CheckoutEvent.Paid -> currentOnPaid(event.orderId)
            }
        }
    }

    CheckoutScreen(state, controller, onBack)
}

private fun PaymentSheetResult.toOutcome(): PaymentOutcome = when (this) {
    is PaymentSheetResult.Completed -> PaymentOutcome.Completed
    is PaymentSheetResult.Canceled -> PaymentOutcome.Canceled
    is PaymentSheetResult.Failed -> PaymentOutcome.Failed(error.localizedMessage ?: "Le paiement a échoué.")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(state: CheckoutUiState, actions: CheckoutActions, onBack: () -> Unit) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.checkout_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !state.isPaying) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                Text(stringResource(R.string.checkout_shipping), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                ShippingForm(state, actions)

                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.checkout_summary), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                state.items.forEach { item ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(
                            "${item.quantity} × ${item.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(Formatters.price(item.lineTotal), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                PriceRow(stringResource(R.string.cart_total), state.total, emphasized = true)

                state.message?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                Column(Modifier.padding(16.dp)) {
                    Button(
                        onClick = actions::onPay,
                        enabled = !state.isPaying && state.items.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        if (state.isPaying) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        } else {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.checkout_pay, Formatters.price(state.total)))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.checkout_secure),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShippingForm(state: CheckoutUiState, actions: CheckoutActions) {
    val focus = LocalFocusManager.current
    val a = state.address
    val fields = listOf(
        Triple(ShippingField.FULL_NAME, a.fullName, R.string.checkout_full_name),
        Triple(ShippingField.ADDRESS, a.address, R.string.checkout_address),
        Triple(ShippingField.CITY, a.city, R.string.checkout_city),
        Triple(ShippingField.POSTAL_CODE, a.postalCode, R.string.checkout_postal_code),
        Triple(ShippingField.PHONE, a.phone, R.string.checkout_phone),
    )
    fields.forEachIndexed { index, (field, value, label) ->
        val isLast = index == fields.lastIndex
        OutlinedTextField(
            value = value,
            onValueChange = { actions.onFieldChange(field, it) },
            label = { Text(stringResource(label)) },
            singleLine = true,
            enabled = !state.isPaying,
            isError = state.showError(field),
            supportingText = if (state.showError(field)) {
                { Text(stringResource(R.string.checkout_field_error)) }
            } else null,
            keyboardOptions = KeyboardOptions(
                keyboardType = when (field) {
                    ShippingField.PHONE -> KeyboardType.Phone
                    else -> KeyboardType.Text
                },
                capitalization = when (field) {
                    ShippingField.POSTAL_CODE -> KeyboardCapitalization.Characters
                    ShippingField.FULL_NAME, ShippingField.CITY -> KeyboardCapitalization.Words
                    else -> KeyboardCapitalization.Sentences
                },
                imeAction = if (isLast) ImeAction.Done else ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(
                onNext = { focus.moveFocus(FocusDirection.Down) },
                onDone = { focus.clearFocus() },
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
