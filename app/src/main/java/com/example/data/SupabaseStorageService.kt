package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class StorageFolder(val path: String) {
    BANNERS("banners"),
    LOGOS("logos"),
    COURSE_COVERS("course-covers"),
    COURSE_MATERIALS("course-materials"),
    BOOKS("books"),
    NOTES("notes"),
    PROFILE_IMAGES("profile-images"),
    CERTIFICATES("certificates"),
    PAYMENT_PROOFS("payment-proofs"),
    APP_UPDATES("app-updates"),
}

data class UploadedAsset(
    val objectPath: String,
    val publicUrl: String,
    val fileName: String,
    val sizeBytes: Long,
)

class SupabaseStorageService(
    private val bucketName: String = "edu-library",
) {
    private val supabaseUrl: String = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val publishableKey: String = try {
        val field = BuildConfig::class.java.getDeclaredField("SUPABASE_PUBLISHABLE_KEY")
        (field.get(null) as? String).orEmpty().trim()
    } catch (_: Exception) {
        ""
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    val isConfigured: Boolean
        get() = supabaseUrl.startsWith("https://") &&
            publishableKey.isNotBlank() &&
            !publishableKey.startsWith("YOUR_")

    val allowedMimeTypes = setOf(
        "application/pdf",
        "image/jpeg",
        "image/png",
        "image/webp",
    )

    val allowedImageMimeTypes = setOf(
        "image/jpeg",
        "image/png",
        "image/webp",
    )

    val allowedUpdateMediaMimeTypes = setOf(
        "image/jpeg",
        "image/png",
        "image/webp",
        "video/mp4",
        "video/webm",
        "video/quicktime",
    )

    private val maxFileBytes = 25L * 1024L * 1024L // 25 MB

    suspend fun uploadUri(
        context: Context,
        uri: Uri,
        folder: StorageFolder,
        allowedTypes: Set<String> = allowedMimeTypes,
    ): Result<UploadedAsset> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Supabase Publishable Key is not configured yet. Add SUPABASE_PUBLISHABLE_KEY in the AI Studio Secrets panel."
                )
            )
        }
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri)?.lowercase() ?: "application/octet-stream"
            if (mimeType !in allowedTypes) {
                return@withContext Result.failure(
                    IllegalArgumentException("Unsupported file type ($mimeType). Allowed: PDF, JPG, PNG, WebP.")
                )
            }
            val displayName = resolveFileName(context, uri)
            val ext = displayName.substringAfterLast('.', missingDelimiterValue = "")
                .lowercase()
                .filter { it.isLetterOrDigit() }
                .take(8)
                .ifBlank {
                    when (mimeType) {
                        "application/pdf" -> "pdf"
                        "image/png" -> "png"
                        "image/webp" -> "webp"
                        else -> "jpg"
                    }
                }
            val bytes = resolver.openInputStream(uri)?.use { stream ->
                val buffer = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = stream.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > maxFileBytes) {
                        return@withContext Result.failure(
                            IllegalArgumentException("File exceeds the 25 MB upload limit.")
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext Result.failure(IllegalStateException("Could not open selected file."))

            val safeName = "${UUID.randomUUID()}.$ext"
            val objectPath = "${folder.path}/$safeName"
            val endpoint = "$supabaseUrl/storage/v1/object/$bucketName/$objectPath"

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("apikey", publishableKey)
                .addHeader("Authorization", "Bearer $publishableKey")
                .addHeader("x-upsert", "false")
                .post(bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errText = response.body?.string()?.take(240).orEmpty()
                    return@withContext Result.failure(
                        IllegalStateException("Upload failed (HTTP ${response.code}): ${errText.ifBlank { response.message }}")
                    )
                }
            }
            val publicUrl = "$supabaseUrl/storage/v1/object/public/$bucketName/$objectPath"
            Result.success(
                UploadedAsset(
                    objectPath = objectPath,
                    publicUrl = publicUrl,
                    fileName = displayName,
                    sizeBytes = bytes.size.toLong(),
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadToCache(
        context: Context,
        fileUrl: String,
        cacheKey: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        if (fileUrl.isBlank() || (!fileUrl.startsWith("https://") && !fileUrl.startsWith("http://"))) {
            return@withContext Result.failure(IllegalArgumentException("Invalid PDF URL."))
        }
        try {
            val safeKey = cacheKey.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(80).ifBlank { "doc" }
            val dir = File(context.cacheDir, "pdf_cache").apply { mkdirs() }
            val target = File(dir, "$safeKey.pdf")
            if (target.exists() && target.length() > 100L) {
                return@withContext Result.success(target)
            }
            val reqBuilder = Request.Builder().url(fileUrl).get()
            val parsedTarget = runCatching { java.net.URI(fileUrl) }.getOrNull()
            val parsedBase = runCatching { java.net.URI(supabaseUrl) }.getOrNull()
            val sameSupabaseHost = parsedTarget != null &&
                parsedBase != null &&
                parsedTarget.scheme.equals("https", ignoreCase = true) &&
                parsedTarget.host.equals(parsedBase.host, ignoreCase = true)
            if (isConfigured && sameSupabaseHost) {
                reqBuilder.addHeader("apikey", publishableKey)
                reqBuilder.addHeader("Authorization", "Bearer $publishableKey")
            }
            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Could not load PDF (HTTP ${response.code}).")
                    )
                }
                val body = response.body ?: return@withContext Result.failure(
                    IllegalStateException("Empty PDF response.")
                )
                target.outputStream().use { out ->
                    body.byteStream().copyTo(out)
                }
            }
            Result.success(target)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: "upload"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "upload"
    }
}
