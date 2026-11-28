package com.instaget.downloader.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import java.net.UnknownHostException
import androidx.annotation.StringRes
import com.instaget.downloader.R
import com.instaget.downloader.data.ScrapeErrors
import com.instaget.downloader.i18n.LocaleManager
import com.instaget.downloader.ui.UiText
import com.instaget.downloader.ads.CreditsManager
import com.instaget.downloader.data.db.AppDatabase
import com.instaget.downloader.data.db.MediaItem
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class DownloadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val KEY_MEDIA_URL = "mediaUrl"
        const val KEY_FILENAME = "filename"
        const val KEY_PROGRESS = "progress"
        const val KEY_SAVED_URI = "savedUri"
        const val KEY_SHORTCODE = "shortcode"
        const val KEY_ORIGINAL_URL = "originalUrl"
        const val KEY_MEDIA_TYPE = "mediaType"
        const val KEY_THUMBNAIL_URL = "thumbnailUrl"
        const val KEY_USERNAME = "username"
        const val KEY_CAPTION = "caption"
        const val KEY_NOTIFY_ON_COMPLETE = "notifyOnComplete"
        const val KEY_REFERER = "referer"
        const val KEY_COOKIE = "cookie"
        const val KEY_CONSUME_CREDIT = "consumeCredit"
        const val KEY_IS_PREMIUM = "isPremium"
        private const val TAG = "DownloadWorker"
        private const val CHANNEL_ID = "fetchin_downloads"
    }

    // Resolved lazily per-task so inputData is available
    private val client by lazy {
        val referer = inputData.getString(KEY_REFERER) ?: "https://www.instagram.com/"
        val cookie = inputData.getString(KEY_COOKIE) ?: ""
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val reqBuilder = chain.request().newBuilder()
                    .header("Referer", referer)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                    .header("Accept", "image/webp,image/apng,image/*,video/*,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                if (cookie.isNotBlank()) {
                    reqBuilder.header("Cookie", cookie)
                }
                chain.proceed(reqBuilder.build())
            }
            .build()
    }

    override suspend fun doWork(): Result {
        val mediaUrl = inputData.getString(KEY_MEDIA_URL)
            ?: return Result.failure(workDataOf("error" to "No URL provided"))
        val filename = inputData.getString(KEY_FILENAME) ?: "InstGet_${System.currentTimeMillis()}"

        return try {
            setProgress(workDataOf(KEY_PROGRESS to 0))

            val request = Request.Builder().url(mediaUrl).build()
            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                Log.e(TAG, "Download failed: HTTP ${response.code}")
                response.close()
                return Result.failure(workDataOf("error" to "HTTP ${response.code}"))
            }

            val body = response.body ?: return Result.failure(workDataOf("error" to "Empty body"))
            val contentLength = body.contentLength()
            val isVideo = filename.endsWith(".mp4", ignoreCase = true)

            val savedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveViaMediaStore(body.byteStream(), filename, isVideo, contentLength)
            } else {
                saveToFile(body.byteStream(), filename, isVideo, contentLength)
            } ?: return Result.failure(workDataOf("error" to ScrapeErrors.SAVE_FAILED))

            Log.d(TAG, "Saved to: $savedUri")
            setProgress(workDataOf(KEY_PROGRESS to 100))

            val shortcode = inputData.getString(KEY_SHORTCODE) ?: ""
            val originalUrl = inputData.getString(KEY_ORIGINAL_URL) ?: ""
            val mediaType = inputData.getString(KEY_MEDIA_TYPE) ?: if (isVideo) "VIDEO" else "IMAGE"
            val thumbnailUrl = inputData.getString(KEY_THUMBNAIL_URL) ?: ""
            val username = inputData.getString(KEY_USERNAME) ?: ""
            val caption = inputData.getString(KEY_CAPTION) ?: ""
            val uriString = savedUri.toString()

            AppDatabase.getInstance(applicationContext).mediaDao().insert(
                MediaItem(
                    shortcode = shortcode,
                    originalUrl = originalUrl,
                    localPath = uriString,
                    mediaType = mediaType.uppercase(),
                    thumbnailPath = uriString,
                    fileName = filename,
                    downloadedAt = System.currentTimeMillis(),
                    username = username,
                    caption = caption
                )
            )

            // Consumed here (atomic with the save above) rather than via a UI-layer WorkInfo
            // observer, which can silently miss the callback under rapid successive downloads.
            if (inputData.getBoolean(KEY_CONSUME_CREDIT, false) &&
                !inputData.getBoolean(KEY_IS_PREMIUM, false)
            ) {
                CreditsManager.consumeCredit(applicationContext)
            }

            val notify = inputData.getBoolean(KEY_NOTIFY_ON_COMPLETE, false)
            if (notify) postNotification(R.string.notif_download_complete, filename)

            Result.success(workDataOf(KEY_SAVED_URI to uriString))
        } catch (e: CancellationException) {
            // Worker was stopped by the system — re-throw so WorkManager handles it cleanly
            throw e
        } catch (e: UnknownHostException) {
            Log.w(TAG, "DNS failure (attempt ${runAttemptCount + 1}): ${e.message}")
            if (runAttemptCount >= 2) {
                val notify = inputData.getBoolean(KEY_NOTIFY_ON_COMPLETE, false)
                if (notify) postNotification(R.string.notif_download_failed, strings.getString(R.string.err_network))
                Result.failure(workDataOf("error" to ScrapeErrors.NETWORK))
            } else {
                Result.retry()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Download error", e)
            val notify = inputData.getBoolean(KEY_NOTIFY_ON_COMPLETE, false)
            if (notify) postNotification(R.string.notif_download_failed, UiText.error(strings, e.message, R.string.err_download_failed))
            Result.failure(workDataOf("error" to (e.message ?: "Unknown error")))
        }
    }

    /** Resources in the user's chosen app language (the application context isn't, below Android 13). */
    private val strings: Context get() = LocaleManager.localized(applicationContext)

    private fun postNotification(@StringRes title: Int, text: String) {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, strings.getString(R.string.notif_channel_downloads), NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
        }

        val launchIntent = Intent(applicationContext, com.instaget.downloader.MainActivity::class.java).apply {
            putExtra("navigate_to", "library")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext, 0, launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_download_arrow)
            .setContentTitle(strings.getString(title))
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) {
            manager.notify(System.currentTimeMillis().toInt(), notification)
        }
    }

    private suspend fun saveViaMediaStore(
        inputStream: java.io.InputStream,
        filename: String,
        isVideo: Boolean,
        contentLength: Long
    ): Uri? {
        val mimeType = if (isVideo) "video/mp4" else "image/jpeg"
        val relativePath = "DCIM/InstGet"
        val collection = if (isVideo)
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        else
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val resolver = applicationContext.contentResolver
        val uri = resolver.insert(collection, values) ?: return null

        try {
            resolver.openOutputStream(uri)?.use { out ->
                val buffer = ByteArray(8192)
                var downloaded = 0L
                var lastReported = -1
                var read: Int
                while (inputStream.read(buffer).also { read = it } != -1) {
                    out.write(buffer, 0, read)
                    downloaded += read
                    if (contentLength > 0) {
                        val pct = (downloaded * 100 / contentLength).toInt()
                        if (pct != lastReported) {
                            lastReported = pct
                            setProgress(workDataOf(KEY_PROGRESS to pct))
                        }
                    }
                }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    private suspend fun saveToFile(
        inputStream: java.io.InputStream,
        filename: String,
        isVideo: Boolean,
        contentLength: Long
    ): Uri? {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
            "InstGet"
        )
        dir.mkdirs()
        val file = File(dir, filename)

        FileOutputStream(file).use { out ->
            val buffer = ByteArray(8192)
            var downloaded = 0L
            var lastReported = -1
            var read: Int
            while (inputStream.read(buffer).also { read = it } != -1) {
                out.write(buffer, 0, read)
                downloaded += read
                if (contentLength > 0) {
                    val pct = (downloaded * 100 / contentLength).toInt()
                    if (pct != lastReported) {
                        lastReported = pct
                        setProgress(workDataOf(KEY_PROGRESS to pct))
                    }
                }
            }
        }

        // Notify MediaStore
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DATA, file.absolutePath)
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(
                MediaStore.MediaColumns.MIME_TYPE,
                if (isVideo) "video/mp4" else "image/jpeg"
            )
        }
        val collection = if (isVideo)
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        else
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        return applicationContext.contentResolver.insert(collection, values)
            ?: Uri.fromFile(file)
    }
}
