package com.example.store_app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.example.store_app.models.Repositories
import com.example.store_app.models.SessionStore
import com.example.store_app.models.TokenHolder
import com.example.store_app.models.remote.ApiClient
import com.stripe.android.PaymentConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class StoreApplication : Application(), SingletonImageLoader.Factory {

    /** Portée de l'application : vit aussi longtemps que le processus. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Repositories.init(this)
        // Canaux de notifications push (obligatoires depuis Android 8).
        com.example.store_app.push.PushChannels.create(this)

        // Clé PUBLIABLE (pk_test_…) : faite pour être dans l'app. La clé secrète reste sur le serveur.
        PaymentConfiguration.init(this, BuildConfig.STRIPE_PUBLISHABLE_KEY)

        // Jeton de la session précédente chargé en mémoire, hors du fil principal.
        appScope.launch { TokenHolder.token = SessionStore(this@StoreApplication).token.first() }
    }

    /**
     * Configuration unique du chargeur d'images (Coil) :
     * cache mémoire limité à 20 % de la RAM accordée à l'app, cache disque de 50 Mo,
     * même client HTTP que l'API (connexions partagées, sans le jeton).
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { ApiClient.baseClient })) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.20).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
}
