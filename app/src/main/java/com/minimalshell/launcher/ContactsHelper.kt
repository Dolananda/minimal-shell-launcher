package com.minimalshell.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String
)

object ContactsHelper {

    private val phoneRegex = Regex("^[+\\d\\s()\\-]{3,}$")

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun isPhoneNumber(query: String): Boolean = phoneRegex.matches(query.trim())

    fun findContacts(context: Context, query: String, limit: Int = 3): List<ContactMatch> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        if (isPhoneNumber(q)) return listOf(ContactMatch(q, q))
        if (!hasPermission(context)) return emptyList()

        val results = mutableListOf<ContactMatch>()
        val seenNumbers = mutableSetOf<String>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%$q%")
        val sortOrder = "${ContactsContract.CommonDataKinds.Phone.STARRED} DESC, " +
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && results.size < limit) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                    val num = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    val normalized = num.replace(Regex("[^+\\d]"), "")
                    if (name.isNotEmpty() && normalized.isNotEmpty() && seenNumbers.add(normalized)) {
                        results.add(ContactMatch(name, num))
                    }
                }
            }
        }
        return results
    }
}
