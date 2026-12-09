package com.example.store_app.models

interface ProductRepository {
    suspend fun getProducts(query: ProductQuery, forceRefresh: Boolean = false): ApiResult<ProductPage>
    suspend fun getProduct(id: String, forceRefresh: Boolean = false): ApiResult<Product>
    suspend fun getPopular(forceRefresh: Boolean = false): ApiResult<List<Product>>
    suspend fun getRecommended(forceRefresh: Boolean = false): ApiResult<List<Product>>
}
