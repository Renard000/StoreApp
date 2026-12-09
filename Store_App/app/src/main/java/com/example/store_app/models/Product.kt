package com.example.store_app.models

data class Product(
    val id: String,
    val name: String,
    val price: Double,
    val quantity: Int,
    val description: String,
    val category: String,
    val subCategory: String,
    val imageUrls: List<String>,
    /** Vendeur (boutique) qui vend ce produit. */
    val vendorId: String = "",
) {
    val inStock: Boolean get() = quantity > 0
    val mainImageUrl: String? get() = imageUrls.firstOrNull()
}

/** Une page de résultats : on ne charge jamais tout le catalogue d'un coup. */
data class ProductPage(
    val items: List<Product>,
    val page: Int,
    val pages: Int,
    val total: Int,
) {
    val hasMore: Boolean get() = page < pages
}

/** Critères de recherche. Data class : sert directement de clé de cache (equals/hashCode générés). */
data class ProductQuery(
    val q: String? = null,
    val category: String? = null,
    val subCategory: String? = null,
    val vendorId: String? = null,
    val page: Int = 1,
    val limit: Int = 20,
)
