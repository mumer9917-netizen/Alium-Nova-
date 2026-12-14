package com.alium.launcher.data.search

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alium.launcher.data.apps.AppRepository
import com.alium.launcher.data.apps.AppShortcutItem
import com.alium.launcher.data.apps.InstalledApp
import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.data.settings.SearchProvider
import com.alium.launcher.domain.search.MathEvalResult
import com.alium.launcher.domain.search.SearchEngine
import com.alium.launcher.domain.search.UnitConversionResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException

@Immutable
data class ContactSearchResult(
    val id: Long,
    val displayName: String,
    val phoneNumber: String,
    val lookupUri: String
)

@Immutable
data class UnifiedSearchResults(
    val query: String = "",
    val apps: List<InstalledApp> = emptyList(),
    val shortcuts: List<AppShortcutItem> = emptyList(),
    val contacts: List<ContactSearchResult> = emptyList(),
    val mathResult: MathEvalResult? = null,
    val unitResult: UnitConversionResult? = null,
    val contactsPermissionGranted: Boolean = false
)

private val Context.searchHistoryStore: DataStore<Preferences> by preferencesDataStore(
    name = "alium_search_history"
)

class SearchRepository(
    private val context: Context,
    private val appRepository: AppRepository,
    private val searchEngine: SearchEngine,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    val recentSearchesFlow: Flow<List<String>> = context.searchHistoryStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs ->
            val raw = prefs[KEY_RECENT_SEARCHES].orEmpty()
            if (raw.isBlank()) emptyList() else raw.split('\n').filter { it.isNotBlank() }
        }

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun search(
        query: String,
        installedApps: List<InstalledApp>,
        settings: AliumSettings
    ): UnifiedSearchResults = withContext(ioDispatcher) {
        val clean = query.trim()
        val hasContactsPerm = hasContactsPermission()
        if (clean.isBlank()) {
            return@withContext UnifiedSearchResults(
                query = "",
                contactsPermissionGranted = hasContactsPerm
            )
        }

        val matchingApps = searchEngine.rankApps(clean, installedApps, limit = 12)
        val matchingShortcuts = matchingApps.take(4)
            .flatMap { appRepository.getShortcuts(it.packageName, it.componentName) }
            .filter {
                it.shortLabel.contains(clean, ignoreCase = true) ||
                    it.longLabel.contains(clean, ignoreCase = true)
            }
            .take(6)

        val math = if (settings.searchCalculatorEnabled) searchEngine.evaluateMath(clean) else null
        val unit = if (settings.searchUnitConverterEnabled) searchEngine.evaluateUnitConversion(clean) else null
        val contacts = if (settings.searchContactsEnabled && hasContactsPerm) {
            queryContacts(clean)
        } else {
            emptyList()
        }

        UnifiedSearchResults(
            query = clean,
            apps = matchingApps,
            shortcuts = matchingShortcuts,
            contacts = contacts,
            mathResult = math,
            unitResult = unit,
            contactsPermissionGranted = hasContactsPerm
        )
    }

    suspend fun recordRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        context.searchHistoryStore.edit { prefs ->
            val existing = prefs[KEY_RECENT_SEARCHES]
                .orEmpty()
                .split('\n')
                .filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
            val updated = (listOf(clean) + existing).take(10)
            prefs[KEY_RECENT_SEARCHES] = updated.joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() {
        context.searchHistoryStore.edit { prefs ->
            prefs.remove(KEY_RECENT_SEARCHES)
        }
    }

    fun createWebSearchIntent(query: String, provider: SearchProvider): Intent {
        val encoded = Uri.encode(query.trim())
        val url = provider.queryUrlTemplate.replace("%s", encoded)
        return Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createContactDialIntent(phoneNumber: String): Intent {
        return Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phoneNumber)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun queryContacts(query: String): List<ContactSearchResult> {
        val results = mutableListOf<ContactSearchResult>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%$query%")

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val lookupIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val seenIds = mutableSetOf<Long>()
                while (cursor.moveToNext() && results.size < 6) {
                    val contactId = cursor.getLong(idIdx)
                    if (!seenIds.add(contactId)) continue
                    val name = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: continue
                    val number = cursor.getString(numIdx)?.takeIf { it.isNotBlank() } ?: continue
                    val lookupKey = cursor.getString(lookupIdx).orEmpty()
                    val lookupUri = ContactsContract.Contacts.getLookupUri(contactId, lookupKey)?.toString().orEmpty()
                    results += ContactSearchResult(
                        id = contactId,
                        displayName = name,
                        phoneNumber = number,
                        lookupUri = lookupUri
                    )
                }
            }
        }
        return results
    }

    companion object {
        private val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches")
    }
}
