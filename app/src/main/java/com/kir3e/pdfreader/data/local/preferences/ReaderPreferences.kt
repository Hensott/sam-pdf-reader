package com.kir3e.pdfreader.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kir3e.pdfreader.domain.model.ReadingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reader_preferences"
)

class ReaderPreferences(context: Context) {

    private val dataStore = context.applicationContext.readerDataStore

    fun observeDefaultReadingMode(): Flow<ReadingMode> =
        dataStore.data.map { prefs ->
            ReadingMode.fromStorage(prefs[KEY_DEFAULT_READING_MODE])
        }

    suspend fun getDefaultReadingMode(): ReadingMode =
        observeDefaultReadingMode().first()

    suspend fun setDefaultReadingMode(mode: ReadingMode) {
        dataStore.edit { prefs ->
            prefs[KEY_DEFAULT_READING_MODE] = mode.name
        }
    }

    suspend fun getLastOpenedBookId(): Long? =
        dataStore.data.first()[KEY_LAST_OPENED_BOOK_ID]

    suspend fun setLastOpenedBookId(bookId: Long?) {
        dataStore.edit { prefs ->
            if (bookId == null) {
                prefs.remove(KEY_LAST_OPENED_BOOK_ID)
            } else {
                prefs[KEY_LAST_OPENED_BOOK_ID] = bookId
            }
        }
    }

    fun observeLibraryOnboardingCompleted(): Flow<Boolean> =
        dataStore.data.map { prefs ->
            prefs[KEY_LIBRARY_ONBOARDING_COMPLETED] ?: false
        }

    suspend fun setLibraryOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LIBRARY_ONBOARDING_COMPLETED] = completed
        }
    }

    fun observeReaderOnboardingCompleted(): Flow<Boolean> =
        dataStore.data.map { prefs ->
            prefs[KEY_READER_ONBOARDING_COMPLETED] ?: false
        }

    suspend fun setReaderOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_READER_ONBOARDING_COMPLETED] = completed
        }
    }

    private companion object {
        val KEY_LAST_OPENED_BOOK_ID = longPreferencesKey("last_opened_book_id")
        val KEY_DEFAULT_READING_MODE = stringPreferencesKey("default_reading_mode")
        val KEY_LIBRARY_ONBOARDING_COMPLETED = booleanPreferencesKey("is_library_onboarding_completed")
        val KEY_READER_ONBOARDING_COMPLETED = booleanPreferencesKey("is_reader_onboarding_completed")
    }
}
