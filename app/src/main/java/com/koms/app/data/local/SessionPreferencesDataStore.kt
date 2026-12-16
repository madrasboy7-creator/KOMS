package com.koms.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.koms.app.domain.model.PortalRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface SessionPreferencesRepository {
    val activePortal: Flow<PortalRole>
    suspend fun setActivePortal(role: PortalRole)
    suspend fun clearSessionPreferences()
}

@Singleton
class SessionPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SessionPreferencesRepository {

    override val activePortal: Flow<PortalRole> = dataStore.data.map { preferences ->
        val rawRole = preferences[ACTIVE_PORTAL_KEY]
        PortalRole.entries.firstOrNull { it.name == rawRole } ?: PortalRole.PUBLIC
    }

    override suspend fun setActivePortal(role: PortalRole) {
        dataStore.edit { preferences ->
            preferences[ACTIVE_PORTAL_KEY] = role.name
        }
    }

    override suspend fun clearSessionPreferences() {
        dataStore.edit { preferences ->
            preferences.clear()
        }
    }

    private companion object {
        val ACTIVE_PORTAL_KEY = stringPreferencesKey("active_portal")
    }
}
