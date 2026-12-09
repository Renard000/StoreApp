package com.example.store_app.models

interface CategoryRepository {
    suspend fun getCategories(forceRefresh: Boolean = false): ApiResult<List<Category>>
    suspend fun getSubCategories(categoryId: String, forceRefresh: Boolean = false): ApiResult<List<SubCategory>>
}
