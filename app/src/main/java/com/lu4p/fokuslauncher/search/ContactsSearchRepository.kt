package com.lu4p.fokuslauncher.search

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactsSearchRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    @Volatile
    private var cachedWhatsAppInstalled: Boolean? = null

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun searchContacts(query: String, limit: Int = 8): List<GlobalSearchContact> =
        withContext(Dispatchers.IO) {
            if (!hasPermission()) return@withContext emptyList()
            val trimmed = query.trim()
            if (trimmed.isBlank()) return@withContext emptyList()

            val projection =
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
                )
            val filterUri =
                Uri.withAppendedPath(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI,
                    Uri.encode(trimmed),
                )

            val grouped = LinkedHashMap<Long, MutableContact>()
            runCatching {
                context.contentResolver
                    .query(
                        filterUri,
                        projection,
                        null,
                        null,
                        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
                    )?.use { cursor ->
                        val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                        val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                        val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)

                        while (cursor.moveToNext() && grouped.size < limit) {
                            val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                            val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)?.trim().orEmpty()
                            val rawNum = (if (numIdx >= 0) cursor.getString(numIdx) else null)?.trim().orEmpty()
                            val photo = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                            if (name.isBlank() || rawNum.isBlank()) continue

                            val entry =
                                grouped.getOrPut(id) {
                                    MutableContact(
                                        id = id,
                                        name = name,
                                        photoUri = photo,
                                    )
                                }
                            val normalized = rawNum.replace(PHONE_STRIP_REGEX, "")
                            if (entry.numbers.none { it.replace(PHONE_STRIP_REGEX, "") == normalized }) {
                                entry.numbers.add(rawNum)
                            }
                        }
                    }
            }

            grouped.values.map { entry ->
                GlobalSearchContact(
                    contactId = entry.id,
                    displayName = entry.name,
                    primaryNumber = entry.numbers.first(),
                    allNumbers = entry.numbers.toList(),
                    photoUri = entry.photoUri,
                )
            }
        }

    fun dialContact(number: String) {
        val intent =
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        runCatching { context.startActivity(intent) }
    }

    fun smsContact(number: String) {
        val intent =
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        runCatching { context.startActivity(intent) }
    }

    fun isWhatsAppInstalled(): Boolean {
        cachedWhatsAppInstalled?.let { return it }
        val installed =
            runCatching {
                context.packageManager.getPackageInfo("com.whatsapp", 0)
                true
            }.getOrDefault(false)
        cachedWhatsAppInstalled = installed
        return installed
    }

    fun openWhatsApp(number: String) {
        val digits = number.filter { it.isDigit() || it == '+' }
        val clean = digits.removePrefix("+")
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$clean")).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        val launch = { runCatching { context.startActivity(intent) }; Unit }
        val pauseManager = MindfulPauseManager.instance
        if (pauseManager != null) {
            pauseManager.launchOrPause("com.whatsapp", "WhatsApp", launch)
        } else {
            launch()
        }
    }

    private data class MutableContact(
        val id: Long,
        val name: String,
        val photoUri: String?,
        val numbers: MutableList<String> = mutableListOf(),
    )

    private companion object {
        val PHONE_STRIP_REGEX = Regex("""[\s\-()]""")
    }
}
