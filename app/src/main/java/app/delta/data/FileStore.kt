package app.delta.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/** Copia fotos e arquivos para a pasta interna do app, para não sumirem se apagados da galeria. */
class FileStore(private val context: Context) {
    val photosDir: File get() = File(context.filesDir, "photos").apply { mkdirs() }
    val gpxDir: File get() = File(context.filesDir, "gpx").apply { mkdirs() }

    fun savePhoto(uri: Uri): String? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 3200 || bounds.outHeight / sample > 3200) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: throw IllegalStateException("imagem ilegível")
        val scale = minOf(1f, 1600f / maxOf(bmp.width, bmp.height))
        val out = if (scale < 1f) {
            Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
        } else {
            bmp
        }
        val file = File(photosDir, newId() + ".jpg")
        FileOutputStream(file).use { out.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        file.absolutePath
    } catch (_: Exception) {
        null
    }

    fun saveGpx(uri: Uri): String? {
        return try {
            val file = File(gpxDir, newId() + ".gpx")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { input.copyTo(it) }
            } ?: return null
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    /** Lê os pontos de um GPX (trkpt e rtept). */
    fun gpxPoints(path: String): List<Pair<Double, Double>> = try {
        val text = File(path).readText()
        val re = Regex("<(?:trkpt|rtept)[^>]*?lat=\"([-0-9.]+)\"[^>]*?lon=\"([-0-9.]+)\"")
        val re2 = Regex("<(?:trkpt|rtept)[^>]*?lon=\"([-0-9.]+)\"[^>]*?lat=\"([-0-9.]+)\"")
        val a = re.findAll(text).map { it.groupValues[1].toDouble() to it.groupValues[2].toDouble() }.toList()
        a.ifEmpty { re2.findAll(text).map { it.groupValues[2].toDouble() to it.groupValues[1].toDouble() }.toList() }
    } catch (_: Exception) {
        emptyList()
    }
}
