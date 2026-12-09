package com.example.store_app.models.remote

import com.example.store_app.models.SubCategory
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SubCategoryDto(
    @SerialName("_id") val id: String,
    val categoryId: String,
    val categoryName: String,
    val subCategoryName: String,
    val image: String,
)

fun SubCategoryDto.toDomain() = SubCategory(
    id = id,
    categoryId = categoryId,
    categoryName = categoryName,
    name = subCategoryName,
    imageUrl = resolveMediaUrl(image),
)
