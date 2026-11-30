package com.example.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import com.example.data.model.PhotoMediaItem
import com.example.data.model.ScreenshotFormat
import com.example.data.model.StorageStats
import com.example.data.model.VideoMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume

class MediaStoreRepository(private val context: Context) {

    private val resolver: ContentResolver = context.contentResolver

    // Bounded 16-entry thumbnail cache optimized for 3-4 GB RAM devices
    private val thumbnailCache = object : LruCache<Long, Bitmap>(16) {}

    fun sanitizeFileName(rawName: String): String {
        val cleaned = rawName.trim().replace(Regex("[^a-zA-Z0-9._ -]"), "_")
        return cleaned.ifBlank { "SRPDMT_${System.currentTimeMillis()}" }
    }

    suspend fun saveVideoToMediaStore(
        sourceFile: File,
        displayName: String,
        durationMs: Long,
        width: Int,
        height: Int
    ): Uri? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() <= 0L) return@withContext null
        val safeName = sanitizeFileName(displayName).let {
            if (it.endsWith(".mp4", ignoreCase = true)) it else "$it.mp4"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/SRPDMT")
                put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000)
                put(MediaStore.Video.Media.DURATION, durationMs)
                put(MediaStore.Video.Media.WIDTH, width)
                put(MediaStore.Video.Media.HEIGHT, height)
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext null
            return@withContext runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
                val doneValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                sourceFile.delete()
                uri
            }.getOrElse {
                runCatching { resolver.delete(uri, null, null) }
                null
            }
        } else {
            @Suppress("DEPRECATION")
            val moviesRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val targetDir = File(moviesRoot, "SRPDMT").apply { if (!exists()) mkdirs() }
            val destFile = File(targetDir, safeName)
            return@withContext runCatching {
                sourceFile.inputStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                }
                sourceFile.delete()
                scanFileForUri(destFile, "video/mp4")
            }.getOrNull()
        }
    }

    suspend fun saveScreenshotToMediaStore(
        bitmap: Bitmap,
        displayName: String,
        format: ScreenshotFormat,
        jpegQuality: Int
    ): Uri? = withContext(Dispatchers.IO) {
        val base = sanitizeFileName(displayName).substringBeforeLast(".")
        val fileName = "$base.${format.extension}"
        val compressFormat = when (format) {
            ScreenshotFormat.PNG -> Bitmap.CompressFormat.PNG
            ScreenshotFormat.JPEG -> Bitmap.CompressFormat.JPEG
        }
        val quality = if (format == ScreenshotFormat.PNG) 100 else jpegQuality.coerceIn(50, 100)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SRPDMT")
                put(MediaStore.Images.Media.DATE_ADDED, System.currentTimeMillis() / 1000)
                put(MediaStore.Images.Media.WIDTH, bitmap.width)
                put(MediaStore.Images.Media.HEIGHT, bitmap.height)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext null
            return@withContext runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(compressFormat, quality, out)
                }
                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                uri
            }.getOrElse {
                runCatching { resolver.delete(uri, null, null) }
                null
            }
        } else {
            @Suppress("DEPRECATION")
            val picsRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val targetDir = File(picsRoot, "SRPDMT").apply { if (!exists()) mkdirs() }
            val destFile = File(targetDir, fileName)
            return@withContext runCatching {
                FileOutputStream(destFile).use { out ->
                    bitmap.compress(compressFormat, quality, out)
                }
                scanFileForUri(destFile, format.mimeType)
            }.getOrNull()
        }
    }

    private suspend fun scanFileForUri(file: File, mimeType: String): Uri? =
        suspendCancellableCoroutine { cont ->
            MediaScannerConnection.scanFile(
                context,
                arrayOf(file.absolutePath),
                arrayOf(mimeType)
            ) { _, uri ->
                if (cont.isActive) {
                    cont.resume(uri ?: Uri.fromFile(file))
                }
            }
        }

    suspend fun loadVideos(): List<VideoMediaItem> = withContext(Dispatchers.IO) {
        val list = mutableListOf<VideoMediaItem>()
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()

        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
            selectionArgs = arrayOf("%Movies/SRPDMT%")
        } else {
            @Suppress("DEPRECATION")
            selection = "${MediaStore.Video.Media.DATA} LIKE ?"
            selectionArgs = arrayOf("%/Movies/SRPDMT/%")
        }

        runCatching {
            resolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    list.add(
                        VideoMediaItem(
                            id = id,
                            uri = uri,
                            displayName = cursor.getString(nameCol) ?: "Recording_$id.mp4",
                            durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            dateAddedSec = cursor.getLong(dateCol),
                            width = cursor.getInt(wCol),
                            height = cursor.getInt(hCol)
                        )
                    )
                }
            }
        }
        list
    }

    suspend fun loadPhotos(): List<PhotoMediaItem> = withContext(Dispatchers.IO) {
        val list = mutableListOf<PhotoMediaItem>()
        val projection = buildList {
            add(MediaStore.Images.Media._ID)
            add(MediaStore.Images.Media.DISPLAY_NAME)
            add(MediaStore.Images.Media.SIZE)
            add(MediaStore.Images.Media.DATE_ADDED)
            add(MediaStore.Images.Media.WIDTH)
            add(MediaStore.Images.Media.HEIGHT)
            add(MediaStore.Images.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Images.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Images.Media.DATA)
            }
        }.toTypedArray()

        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
            selectionArgs = arrayOf("%Pictures/SRPDMT%")
        } else {
            @Suppress("DEPRECATION")
            selection = "${MediaStore.Images.Media.DATA} LIKE ?"
            selectionArgs = arrayOf("%/Pictures/SRPDMT/%")
        }

        runCatching {
            resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    list.add(
                        PhotoMediaItem(
                            id = id,
                            uri = uri,
                            displayName = cursor.getString(nameCol) ?: "Screenshot_$id.png",
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            dateAddedSec = cursor.getLong(dateCol),
                            width = cursor.getInt(wCol),
                            height = cursor.getInt(hCol),
                            mimeType = cursor.getString(mimeCol) ?: "image/png"
                        )
                    )
                }
            }
        }
        list
    }

    suspend fun loadVideoThumbnail(item: VideoMediaItem): Bitmap? = withContext(Dispatchers.IO) {
        thumbnailCache.get(item.id)?.let { return@withContext it }
        val bmp = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.loadThumbnail(item.uri, Size(480, 270), null)
            } else {
                MediaMetadataRetriever().use { retriever ->
                    retriever.setDataSource(context, item.uri)
                    retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
            }
        }.getOrNull()
        if (bmp != null) {
            thumbnailCache.put(item.id, bmp)
        }
        bmp
    }

    suspend fun renameMedia(uri: Uri, currentName: String, newBaseName: String): Boolean =
        withContext(Dispatchers.IO) {
            val ext = currentName.substringAfterLast(".", "")
            val sanitized = sanitizeFileName(newBaseName).substringBeforeLast(".")
            val finalName = if (ext.isNotEmpty()) "$sanitized.$ext" else sanitized
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, finalName)
            }
            runCatching {
                resolver.update(uri, values, null, null) > 0
            }.getOrDefault(false)
        }

    suspend fun deleteMedia(uri: Uri, id: Long? = null): Boolean = withContext(Dispatchers.IO) {
        if (id != null) thumbnailCache.remove(id)
        runCatching {
            resolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }

    fun buildShareIntent(uri: Uri, mimeType: String, title: String): Intent {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    suspend fun getStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val videos = loadVideos()
        val photos = loadPhotos()
        val cacheBytes = context.cacheDir.listFiles()
            ?.filter { it.isFile }
            ?.sumOf { it.length() } ?: 0L
        val statFs = runCatching { StatFs(context.filesDir.absolutePath) }.getOrNull()
        val freeBytes = statFs?.availableBytes ?: 0L
        StorageStats(
            videoCount = videos.size,
            videoBytes = videos.sumOf { it.sizeBytes },
            photoCount = photos.size,
            photoBytes = photos.sumOf { it.sizeBytes },
            cacheBytes = cacheBytes,
            deviceFreeBytes = freeBytes
        )
    }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        var cleared = 0L
        context.cacheDir.listFiles()?.forEach { file ->
            if (file.isFile && (file.name.startsWith("srpdmt_") || file.extension == "tmp")) {
                val len = file.length()
                if (file.delete()) cleared += len
            }
        }
        cleared
    }
}
