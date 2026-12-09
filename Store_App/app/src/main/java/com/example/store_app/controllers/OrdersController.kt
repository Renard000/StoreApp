package com.example.store_app.controllers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.AccountRepository
import com.example.store_app.models.Order
import com.example.store_app.models.Repositories
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Historique des commandes (la plus récente en premier, triée par le serveur). */
class OrdersController(private val repository: AccountRepository) : ViewModel() {

    private val _orders = MutableStateFlow<LoadState<List<Order>>>(LoadState.Loading)
    val orders: StateFlow<LoadState<List<Order>>> = _orders.asStateFlow()

    init { load() }

    fun onRetry() {
        _orders.value = LoadState.Loading
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val next = repository.getOrders().toLoadState()
            _orders.update { it.replacedBy(next) }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { OrdersController(Repositories.account) } }
    }
}
