package com.example.store_app.models.remote

import com.example.store_app.BuildConfig
import com.example.store_app.models.TokenHolder
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Singleton réseau.
 * - baseClient : client de base, partagé avec Coil pour les images (même pool de connexions et de threads).
 *   Il n'a AUCUN intercepteur : le jeton JWT ne part jamais vers un site d'images externe.
 * - apiClient  : dérivé de baseClient, avec le jeton et les journaux, uniquement pour NOTRE API.
 */
object ApiClient {

    /** Ignore les champs que l'app n'utilise pas (password, __v, vendorId...). */
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true // null ou valeur inconnue → valeur par défaut du champ
        isLenient = true
    }

    val baseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val apiClient: OkHttpClient by lazy {
        baseClient.newBuilder()
            .addInterceptor(AuthInterceptor { TokenHolder.token })
            .apply {
                if (BuildConfig.DEBUG) {
                    // BASIC : méthode, URL, code et durée. Jamais BODY : il afficherait les mots de passe dans Logcat.
                    addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
                }
            }
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(apiClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    /** Crée une interface Retrofit supplémentaire sur le même client (jeton, journaux). */
    fun <T> create(service: Class<T>): T = retrofit.create(service)

    val authApi: AuthApi by lazy { retrofit.create(AuthApi::class.java) }
    val catalogApi: CatalogApi by lazy { retrofit.create(CatalogApi::class.java) }
    val orderApi: OrderApi by lazy { retrofit.create(OrderApi::class.java) }
    val accountApi: AccountApi by lazy { retrofit.create(AccountApi::class.java) }
    val vendorApi: VendorApi by lazy { retrofit.create(VendorApi::class.java) }
    val chatApi: ChatApi by lazy { retrofit.create(ChatApi::class.java) }
    val engagementApi: EngagementApi by lazy { retrofit.create(EngagementApi::class.java) }
    val authExtrasApi: AuthExtrasApi by lazy { retrofit.create(AuthExtrasApi::class.java) }
}
