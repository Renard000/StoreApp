package com.example.store_app.models

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

interface FavoritesRepository {
    /** Flow observé par toute l'app : le cœur se met à jour partout en même temps. */
    val items: Flow<List<FavoriteProduct>>
    suspend fun toggle(product: Product)
    suspend fun remove(productId: String)
}

private val Context.favoritesDataStore: DataStore<Preferences> by preferencesDataStore(name = "favorites")

class DataStoreFavoritesRepository(context: Context, private val json: Json) : FavoritesRepository {

    private val store = context.applicationContext.favoritesDataStore

    override val items: Flow<List<FavoriteProduct>> = store.data
        .map { decode(it[KEY]) }
        .distinctUntilChanged()

    /** Le plus récent en premier. */
    override suspend fun toggle(product: Product) = update { list ->
        if (list.any { it.id == product.id }) list.filterNot { it.id == product.id }
        else listOf(FavoriteProduct.from(product)) + list
    }

    override suspend fun remove(productId: String) = update { list -> list.filterNot { it.id == productId } }

    private suspend fun update(transform: (List<FavoriteProduct>) -> List<FavoriteProduct>) {
        store.edit { prefs -> prefs[KEY] = json.encodeToString(transform(decode(prefs[KEY])).take(MAX)) }
    }

    private fun decode(raw: String?): List<FavoriteProduct> =
        raw?.let { runCatching { json.decodeFromString<List<FavoriteProduct>>(it) }.getOrNull() } ?: emptyList()

    private companion object {
        val KEY = stringPreferencesKey("items")
        const val MAX = 200 // borne la taille du fichier
    }
}
