package com.example.store_app.models.remote

import com.example.store_app.models.Product
import com.example.store_app.models.ProductPage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProductDto(
    @SerialName("_id") val id: String,
    val productName: String,
    val productPrice: Double,
    val quantity: Int,
    val description: String = "",
    val category: String,
    val subCategory: String,
    val images: List<String> = emptyList(),
    val vendorId: String = "",
)

/** Réponse paginée de GET /api/products */
@Serializable
data class ProductPageDto(
    val items: List<ProductDto>,
    val total: Int,
    val page: Int,
    val pages: Int,
)

fun ProductDto.toDomain() = Product(
    id = id,
    name = productName,
    price = productPrice,
    quantity = quantity,
    description = description,
    category = category,
    subCategory = subCategory,
    imageUrls = images.map(::resolveMediaUrl),
    vendorId = vendorId,
)

fun ProductPageDto.toDomain() = ProductPage(
    items = items.map { it.toDomain() },
    page = page,
    pages = pages,
    total = total,
)
