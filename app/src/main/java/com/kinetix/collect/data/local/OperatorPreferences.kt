package com.kinetix.collect.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "operator_prefs")

data class OperatorProfile(
    val displayName: String,
    val operatorId: String,
    val endpointUrl: String
) {
    val isConfigured: Boolean
        get() = displayName.isNotBlank()
}

class OperatorPreferences(private val context: Context) {
    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val OPERATOR_ID = stringPreferencesKey("operator_id")
        val ENDPOINT_URL = stringPreferencesKey("endpoint_url")
    }

    val profileFlow: Flow<OperatorProfile> = context.dataStore.data.map { prefs ->
        OperatorProfile(
            displayName = prefs[Keys.DISPLAY_NAME].orEmpty(),
            operatorId = prefs[Keys.OPERATOR_ID].orEmpty(),
            endpointUrl = prefs[Keys.ENDPOINT_URL].orEmpty()
        )
    }

    suspend fun saveProfile(displayName: String, operatorId: String, endpointUrl: String) {
        val resolvedId = operatorId.ifBlank {
            "opr-" + UUID.randomUUID().toString().replace("-", "").take(12)
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = displayName.trim()
            prefs[Keys.OPERATOR_ID] = resolvedId
            prefs[Keys.ENDPOINT_URL] = endpointUrl.trim()
        }
    }

    suspend fun clearProfile() {
        context.dataStore.edit { it.clear() }
    }
}
