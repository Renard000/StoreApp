package com.example.store_app.controllers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.ApiResult
import com.example.store_app.models.Order
import com.example.store_app.models.OrderRepository
import com.example.store_app.models.OrderStatus
import com.example.store_app.models.Repositories
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Reçu. Si le paiement est encore en confirmation, on revérifie quelques fois puis on s'arrête. */
class ReceiptController(private val orderId: String, private val orders: OrderRepository) : ViewModel() {

    private val _state = MutableStateFlow<LoadState<Order>>(LoadState.Loading)
    val state: StateFlow<LoadState<Order>> = _state.asStateFlow()

    init { load() }

    fun onRetry() {
        _state.value = LoadState.Loading
        load()
    }

    private fun load() {
        viewModelScope.launch {
            repeat(MAX_CHECKS) { attempt ->
                when (val result = orders.getOrder(orderId)) {
                    is ApiResult.Failure -> {
                        if (_state.value !is LoadState.Ready) _state.value = LoadState.Error(result.message)
                        return@launch
                    }
                    is ApiResult.Success -> {
                        _state.value = LoadState.Ready(result.data)
                        if (result.data.status != OrderStatus.PENDING) return@launch
                    }
                }
                if (attempt < MAX_CHECKS - 1) delay(CHECK_DELAY_MS)
            }
        }
    }

    companion object {
        private const val MAX_CHECKS = 5
        private const val CHECK_DELAY_MS = 2_000L

        fun factory(orderId: String) = viewModelFactory {
            initializer { ReceiptController(orderId, Repositories.orders) }
        }
    }
}
