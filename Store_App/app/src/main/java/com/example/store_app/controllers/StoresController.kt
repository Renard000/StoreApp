package com.example.store_app.controllers

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.Repositories
import com.example.store_app.models.Store
import com.example.store_app.models.StoreRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class StoresUiState(
    val stores: LoadState<List<Store>> = LoadState.Loading,
    val query: String = "",
    val isRefreshing: Boolean = false,
)

/** Liste des boutiques. La recherche filtre en local : instantanée, aucune requête réseau. */
class StoresController(private val repository: StoreRepository) : ViewModel() {

    private val all = MutableStateFlow<LoadState<List<Store>>>(LoadState.Loading)
    private val query = MutableStateFlow("")
    private val refreshing = MutableStateFlow(false)
    private var job: Job? = null

    val state: StateFlow<StoresUiState> = combine(all, query, refreshing) { stores, q, refreshing ->
        val filtered = if (stores is LoadState.Ready && q.isNotBlank()) {
            val needle = q.trim()
            LoadState.Ready(stores.data.filter { it.name.contains(needle, true) || it.city.contains(needle, true) })
        } else stores
        StoresUiState(filtered, q, refreshing)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StoresUiState())

    init { load(false) }

    fun onQueryChange(value: String) { query.value = value }

    fun onRetry() { all.value = LoadState.Loading; load(true) }

    fun onRefresh() {
        if (refreshing.value) return
        refreshing.value = true
        load(true).invokeOnCompletion { refreshing.value = false }
    }

    private fun load(force: Boolean): Job {
        job?.cancel()
        return viewModelScope.launch {
            val next = repository.getStores(force).toLoadState()
            all.update { it.replacedBy(next) }
        }.also { job = it }
    }

    companion object {
        val Factory = viewModelFactory { initializer { StoresController(Repositories.stores) } }
    }
}
