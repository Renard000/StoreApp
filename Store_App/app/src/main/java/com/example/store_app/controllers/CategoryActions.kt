package com.example.store_app.controllers

import androidx.compose.runtime.Stable
import com.example.store_app.models.SubCategory

@Stable
interface CategoryActions {
    fun onRetry()
    fun onRetryProducts()
    fun onSubCategorySelected(subCategory: SubCategory?)
    fun onLoadMore()
}
