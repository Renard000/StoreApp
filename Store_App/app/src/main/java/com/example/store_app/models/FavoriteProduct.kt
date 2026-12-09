package com.example.store_app.models

import kotlinx.serialization.Serializable

/** Copie légère d'un produit aimé, enregistrée sur le téléphone : la liste s'affiche même hors ligne. */
@Serializable
data class FavoriteProduct(
    val id: String,
    val name: String,
    val price: Double,
    val imageUrl: String?,
    val quantity: Int,
    val category: String = "",
    val vendorId: String = "",
) {
    fun toProduct() = Product(
        id = id,
        name = name,
        price = price,
        quantity = quantity,
        description = "",
        category = category,
        subCategory = "",
        imageUrls = listOfNotNull(imageUrl),
        vendorId = vendorId,
    )

    companion object {
        fun from(p: Product) = FavoriteProduct(p.id, p.name, p.price, p.mainImageUrl, p.quantity, p.category, p.vendorId)
    }
}
