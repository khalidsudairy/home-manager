package app.homemanager.platform

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import app.homemanager.ui.platform.PickedBytes
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

/**
 * Reads picked, photographed and scanned files into memory, and hands files to other apps through
 * the FileProvider. Photos are shrunk to at most 1600 px and saved as JPEG (quality 0.78), like
 * the web app (src/lib/pickFiles.web.ts).
 */
class MediaFiles(private val context: Context) {
    private val authority = "${context.packageName}.files"
    private val shared = File(context.cacheDir, "shared")
    private val camera = File(context.cacheDir, "camera")

    /** A fresh file the camera app writes the photo into. */
    fun newCameraUri(): Uri {
        camera.mkdirs()
        camera.listFiles()?.forEach { if (it.lastModified() < System.currentTimeMillis() - 86_400_000) it.delete() }
        val file = File(camera, "photo-${System.currentTimeMillis().toString(36)}.jpg")
        return FileProvider.getUriForFile(context, authority, file)
    }

    /** Reads [uri]; photos are resized and turned upright. Returns null if it can't be read. */
    fun read(uri: Uri, fallbackName: String, pages: Int? = null): PickedBytes? {
        val resolver = context.contentResolver
        val name = displayName(uri) ?: fallbackName
        val mime = resolver.getType(uri) ?: guessMime(name)
        val bytes = try {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (_: Exception) {
            null
        } ?: return null
        if (bytes.isEmpty()) return null
        if (mime.startsWith("image/") && mime != "image/gif") {
            val jpeg = shrinkPhoto(bytes) ?: return PickedBytes(name, mime, bytes, pages)
            return PickedBytes(name.substringBeforeLast('.', name) + ".jpg", "image/jpeg", jpeg, pages)
        }
        return PickedBytes(name, mime, bytes, pages)
    }

    /** Writes [bytes] to the share cache and returns a content Uri other apps can read. */
    fun shareUri(bytes: ByteArray, fileName: String): Uri {
        shared.mkdirs()
        val file = File(shared, fileName.replace(Regex("[\\\\/:*?\"<>|]"), "_"))
        file.writeBytes(bytes)
        return FileProvider.getUriForFile(context, authority, file)
    }

    fun open(bytes: ByteArray, mime: String, fileName: String): Boolean {
        val uri = shareUri(bytes, fileName)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun share(bytes: ByteArray, mime: String, fileName: String) {
        val uri = shareUri(bytes, fileName)
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(fileName, uri)
        try {
            context.startActivity(Intent.createChooser(send, fileName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            // Nothing can receive it; the file stays in the cache.
        }
    }

    private fun shrinkPhoto(bytes: ByteArray): ByteArray? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) {
            null
        } else {
            var sample = 1
            while (longest / (sample * 2) >= MAX_SIDE) sample *= 2
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            if (decoded == null) {
                null
            } else {
                val scale = minOf(1f, MAX_SIDE.toFloat() / max(decoded.width, decoded.height))
                val matrix = Matrix().apply {
                    postScale(scale, scale)
                    postRotate(rotationOf(bytes))
                }
                val upright = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                val out = ByteArrayOutputStream()
                upright.compress(Bitmap.CompressFormat.JPEG, 78, out)
                if (upright !== decoded) upright.recycle()
                decoded.recycle()
                out.toByteArray()
            }
        }
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }

    private fun rotationOf(bytes: ByteArray): Float = try {
        when (ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (_: Exception) {
        0f
    }

    private fun displayName(uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }

    private fun guessMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "heic" -> "image/heic"
        "webp" -> "image/webp"
        else -> "application/octet-stream"
    }

    companion object {
        const val MAX_SIDE = 1600
    }
}
