package com.example.store_app.models

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Petit cache en mémoire, réutilisable par tous les repositories (générique) :
 * - chaque valeur expire après `ttlMs` ;
 * - au plus `maxEntries` valeurs : la moins récemment utilisée est retirée (LRU), la mémoire reste bornée ;
 * - Mutex : deux demandes simultanées de la même donnée = une seule requête réseau.
 */
class TimedCache<K : Any, V : Any>(
    private val ttlMs: Long,
    private val maxEntries: Int = 20,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private class Entry<T>(val value: T, val storedAt: Long)

    private val mutex = Mutex()

    // accessOrder = true : l'ordre suit les lectures, l'entrée la plus ancienne est la moins utilisée.
    private val entries = object : LinkedHashMap<K, Entry<V>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, Entry<V>>?) = size > maxEntries
    }

    suspend fun getOrLoad(key: K, forceRefresh: Boolean, load: suspend () -> ApiResult<V>): ApiResult<V> =
        mutex.withLock {
            val cached = entries[key]
            if (!forceRefresh && cached != null && clock() - cached.storedAt < ttlMs) {
                return@withLock ApiResult.Success(cached.value)
            }
            load().also { result ->
                if (result is ApiResult.Success) entries[key] = Entry(result.data, clock())
            }
        }

    /** Ajoute une valeur déjà connue (ex. un produit vu dans une liste). */
    suspend fun put(key: K, value: V) = mutex.withLock { entries[key] = Entry(value, clock()) }
}
