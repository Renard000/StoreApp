package com.example.store_app.models.remote

import com.example.store_app.models.Category
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CategoryDto(
    @SerialName("_id") val id: String,
    val name: String,
    val image: String,
    val banner: String,
)

fun CategoryDto.toDomain() = Category(
    id = id,
    name = name,
    imageUrl = resolveMediaUrl(image),
    bannerUrl = resolveMediaUrl(banner),
)
