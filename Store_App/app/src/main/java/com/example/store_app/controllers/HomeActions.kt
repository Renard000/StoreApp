package com.example.store_app.controllers

import androidx.compose.runtime.Stable
import com.example.store_app.models.Banner

@Stable
interface HomeActions {
    fun onRefresh()
    fun onRetryBanners()
    fun onRetryCategories()
    fun onRetryPopular()
    fun onRetryRecommended()
    fun onBannerClick(banner: Banner)
}
