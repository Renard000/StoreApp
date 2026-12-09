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

private val Context.cartDataStore: DataStore<Preferences> by preferencesDataStore(name = "cart")

/**
 * Panier enregistré avec DataStore (écriture en arrière-plan, jamais sur le fil principal).
 * Chaque modification passe par `edit`, qui est atomique : deux clics rapides ne perdent aucune donnée.
 */
class DataStoreCartRepository(context: Context, private val json: Json) : CartRepository {

    private val store = context.applicationContext.cartDataStore

    override val items: Flow<List<CartItem>> = store.data
        .map { decode(it[KEY]) }
        .distinctUntilChanged() // pas de nouvelle émission si le panier n'a pas réellement changé

    /** Même produit ajouté deux fois : on additionne, sans dépasser le stock. */
    override suspend fun add(item: CartItem) = update { list ->
        val existing = list.firstOrNull { it.productId == item.productId }
        if (existing == null) {
            list + item.copy(quantity = item.quantity.coerceIn(1, item.maxQuantity))
        } else {
            list.map {
                if (it.productId != item.productId) it
                else it.copy(quantity = (it.quantity + item.quantity).coerceAtMost(item.maxQuantity), maxQuantity = item.maxQuantity)
            }
        }
    }

    override suspend fun setQuantity(productId: String, quantity: Int) = update { list ->
        if (quantity <= 0) list.filterNot { it.productId == productId }
        else list.map { if (it.productId == productId) it.copy(quantity = quantity.coerceAtMost(it.maxQuantity)) else it }
    }

    override suspend fun remove(productId: String) = update { list -> list.filterNot { it.productId == productId } }

    override suspend fun clear() {
        store.edit { it.remove(KEY) }
    }

    private suspend fun update(transform: (List<CartItem>) -> List<CartItem>) {
        store.edit { prefs -> prefs[KEY] = json.encodeToString(transform(decode(prefs[KEY]))) }
    }

    /** Panier illisible (ex. ancienne version de l'app) : on repart d'un panier vide plutôt que de planter. */
    private fun decode(raw: String?): List<CartItem> =
        raw?.let { runCatching { json.decodeFromString<List<CartItem>>(it) }.getOrNull() } ?: emptyList()

    private companion object {
        val KEY = stringPreferencesKey("items")
    }
}
