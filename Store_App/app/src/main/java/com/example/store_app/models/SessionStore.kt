package com.example.store_app.models

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Une seule instance de DataStore par fichier : la règle de la bibliothèque. */
private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "session")

/**
 * Garde le jeton JWT et l'utilisateur connecté entre deux lancements de l'app.
 * Tient aussi TokenHolder à jour : les requêtes suivantes partent avec le bon jeton.
 */
class SessionStore(context: Context) {

    private val dataStore = context.applicationContext.sessionDataStore

    val token: Flow<String?> = dataStore.data.map { it[KEY_TOKEN] }

    val user: Flow<User?> = dataStore.data.map { prefs ->
        val id = prefs[KEY_ID] ?: return@map null
        User(id = id, email = prefs[KEY_EMAIL].orEmpty(), fullName = prefs[KEY_NAME].orEmpty())
    }

    suspend fun save(token: String, user: User) {
        dataStore.edit {
            it[KEY_TOKEN] = token
            it[KEY_ID] = user.id
            it[KEY_EMAIL] = user.email
            it[KEY_NAME] = user.fullName
        }
        TokenHolder.token = token
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
        TokenHolder.token = null
    }

    private companion object {
        val KEY_TOKEN = stringPreferencesKey("token")
        val KEY_ID = stringPreferencesKey("user_id")
        val KEY_EMAIL = stringPreferencesKey("user_email")
        val KEY_NAME = stringPreferencesKey("user_name")
    }
}
