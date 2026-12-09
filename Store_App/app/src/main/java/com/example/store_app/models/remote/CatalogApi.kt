package com.example.store_app.models.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** Routes publiques du catalogue. Un paramètre null n'est pas envoyé : Retrofit l'omet de l'URL. */
interface CatalogApi {

    @GET("api/banners")
    suspend fun getBanners(): List<BannerDto>

    @GET("api/categories")
    suspend fun getCategories(): List<CategoryDto>

    @GET("api/subcategories")
    suspend fun getSubCategories(@Query("categoryId") categoryId: String): List<SubCategoryDto>

    @GET("api/products")
    suspend fun getProducts(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("q") q: String? = null,
        @Query("category") category: String? = null,
        @Query("subCategory") subCategory: String? = null,
        @Query("vendorId") vendorId: String? = null,
    ): ProductPageDto

    @GET("api/products/popular")
    suspend fun getPopular(): List<ProductDto>

    @GET("api/recommendations") // personnalisé par l'algorithme du serveur
    suspend fun getRecommended(): List<ProductDto>

    @GET("api/products/{id}")
    suspend fun getProduct(@Path("id") id: String): ProductDto

    @GET("api/vendors")
    suspend fun getStores(): List<StoreDto>
}
