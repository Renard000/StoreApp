package com.example.store_app.controllers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.ApiResult
import com.example.store_app.models.ProductQuery
import com.example.store_app.models.Repositories
import com.example.store_app.models.Store
import com.example.store_app.models.StoreRepository
import com.example.store_app.models.ProductRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Page d'une boutique : ses infos + ses produits (pagination déléguée à ProductPager). */
class StoreController(
    private val storeId: String,
    private val storeRepository: StoreRepository,
    productRepository: ProductRepository,
) : ViewModel() {

    private val pager = ProductPager(viewModelScope, productRepository, ProductQuery(vendorId = storeId))
    val products: StateFlow<ProductFeed> = pager.feed

    private val _store = MutableStateFlow<Store?>(null)
    val store: StateFlow<Store?> = _store.asStateFlow()

    init {
        // La liste des boutiques est déjà en cache : aucune requête en plus la plupart du temps.
        viewModelScope.launch {
            val result = storeRepository.getStores()
            if (result is ApiResult.Success) _store.value = result.data.firstOrNull { it.id == storeId }
        }
    }

    fun onLoadMore() = pager.loadMore()
    fun onRetry() = pager.refresh()

    companion object {
        fun factory(storeId: String) = viewModelFactory {
            initializer { StoreController(storeId, Repositories.stores, Repositories.products) }
        }
    }
}
