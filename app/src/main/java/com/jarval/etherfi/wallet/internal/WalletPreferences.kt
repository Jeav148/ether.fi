package com.jarval.etherfi.wallet.internal

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.walletDataStore: DataStore<Preferences> by preferencesDataStore(name = "wallet")

@Singleton
class WalletPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    val savedAddress: Flow<String?> = context.walletDataStore.data
        .map { it[KEY_ADDRESS] }

    suspend fun saveAddress(address: String) {
        context.walletDataStore.edit { it[KEY_ADDRESS] = address }
    }

    suspend fun clear() {
        context.walletDataStore.edit { it.remove(KEY_ADDRESS) }
    }

    private companion object {
        val KEY_ADDRESS = stringPreferencesKey("connected_address")
    }
}
