package com.lu4p.fokuslauncher.search

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FilesSearchRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun hasPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) {
            return true
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) ==
                    PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    suspend fun searchFiles(query: String, limit: Int = 10): List<GlobalSearchFile> =
        withContext(Dispatchers.IO) {
            if (!hasPermission()) return@withContext emptyList()
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext emptyList()

            val collection =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
                } else {
                    MediaStore.Files.getContentUri("external")
                }

            val projection =
                buildList {
                    add(MediaStore.Files.FileColumns._ID)
                    add(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    add(MediaStore.Files.FileColumns.MIME_TYPE)
                    add(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        add(MediaStore.MediaColumns.RELATIVE_PATH)
                    }
                }.toTypedArray()

            val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
            val args = arrayOf("%$trimmed%")
            val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

            val results = mutableListOf<GlobalSearchFile>()
            runCatching {
                context.contentResolver
                    .query(collection, projection, selection, args, sortOrder)
                    ?.use { cursor ->
                        val idIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                        val nameIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                        val mimeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                        val dateIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                        val pathIdx =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                            } else {
                                -1
                            }

                        while (cursor.moveToNext() && results.size < limit) {
                            val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                            val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)?.trim()
                            if (name.isNullOrBlank()) continue
                            val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                            val dateMod = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                            val relPath = if (pathIdx >= 0) cursor.getString(pathIdx) else null
                            val uri = ContentUris.withAppendedId(collection, id)

                            results.add(
                                GlobalSearchFile(
                                    id = id,
                                    name = name,
                                    mimeType = mime,
                                    relativePath = relPath,
                                    uri = uri,
                                    dateModifiedSeconds = dateMod,
                                ),
                            )
                        }
                    }
            }
            results
        }

    fun openFile(file: GlobalSearchFile): Boolean {
        val intent =
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(file.uri, file.mimeType ?: "*/*")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
