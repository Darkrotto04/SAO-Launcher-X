package com.aincrad.launcher.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.aincrad.launcher.domain.model.PartyMember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Party: kontak berbintang. Bila belum ada yang berbintang, ambil 12 kontak pertama yang punya nomor. */
class ContactsRepository(context: Context) {

    private val appContext = context.applicationContext

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun loadParty(limit: Int = 12): List<PartyMember> = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext emptyList()
        runCatching {
            val starred = queryContacts("${ContactsContract.Contacts.STARRED} = 1", limit)
            starred.ifEmpty { queryContacts("${ContactsContract.Contacts.HAS_PHONE_NUMBER} = 1", limit) }
        }.getOrDefault(emptyList())
    }

    /** Semua kontak yang punya nomor telepon (untuk menu Contacts). */
    suspend fun loadAllContacts(limit: Int = 2000): List<PartyMember> = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext emptyList()
        runCatching { queryAllWithPhones(limit) }.getOrDefault(emptyList())
    }

    /** Satu query ke tabel Phone: jauh lebih cepat daripada query per kontak. */
    private fun queryAllWithPhones(limit: Int): List<PartyMember> {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
        )
        val seen = HashSet<Long>()
        val result = mutableListOf<PartyMember>()
        appContext.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
            val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val photoIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
            while (cursor.moveToNext() && result.size < limit) {
                val id = cursor.getLong(idIdx)
                if (!seen.add(id)) continue
                val name = cursor.getString(nameIdx) ?: continue
                result += PartyMember(id, name, cursor.getString(numIdx), cursor.getString(photoIdx))
            }
        }
        return result
    }

    private fun queryContacts(selection: String, limit: Int): List<PartyMember> {
        val resolver = appContext.contentResolver
        val projection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
            ContactsContract.Contacts.HAS_PHONE_NUMBER,
        )
        val result = mutableListOf<PartyMember>()
        resolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            projection,
            selection,
            null,
            "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID)
            val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
            val photoIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
            val hasPhoneIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.HAS_PHONE_NUMBER)
            while (cursor.moveToNext() && result.size < limit) {
                val id = cursor.getLong(idIdx)
                val name = cursor.getString(nameIdx) ?: continue
                val phone = if (cursor.getInt(hasPhoneIdx) > 0) firstPhone(id) else null
                result += PartyMember(id = id, name = name, phone = phone, photoUri = cursor.getString(photoIdx))
            }
        }
        return result
    }

    private fun firstPhone(contactId: Long): String? {
        appContext.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
            arrayOf(contactId.toString()),
            "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC",
        )?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getString(0)
        }
        return null
    }
}
