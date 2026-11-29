package app.delta.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.sqlite.db.SimpleSQLiteQuery
import app.delta.DeltaApplication
import app.delta.data.db.DeltaDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup completo em um ZIP: o banco SQLite (delta.db, formato aberto) + fotos + GPX.
 */
object BackupManager {

    fun fileName(): String = "delta-backup-${LocalDate.now()}.zip"

    private fun checkpoint(db: DeltaDatabase) {
        db.query(SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)")).use { it.moveToFirst() }
    }

    suspend fun export(context: Context, out: OutputStream) = withContext(Dispatchers.IO) {
        val graph = (context.applicationContext as DeltaApplication).graph
        checkpoint(graph.db)
        val dbFile = context.getDatabasePath(DeltaDatabase.NAME)
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("delta.db"))
            dbFile.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
            for (dir in listOf("photos", "gpx")) {
                File(context.filesDir, dir).listFiles()?.forEach { f ->
                    zip.putNextEntry(ZipEntry("$dir/${f.name}"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    suspend fun exportTo(context: Context, uri: Uri) {
        context.contentResolver.openOutputStream(uri)?.use { export(context, it) }
            ?: throw IllegalStateException("não foi possível abrir o destino")
    }

    /** Lê o resumo de um backup sem restaurar. */
    suspend fun inspect(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        var hasDb = false
        var photos = 0
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input.buffered()).use { zip ->
                var e = zip.nextEntry
                while (e != null) {
                    if (e.name == "delta.db") hasDb = true
                    if (e.name.startsWith("photos/")) photos++
                    e = zip.nextEntry
                }
            }
        }
        if (!hasDb) throw IllegalStateException("arquivo não é um backup do Delta")
        "Backup válido com $photos fotos."
    }

    /** Substitui todos os dados pelo backup e reinicia o app. */
    suspend fun restore(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        inspect(context, uri)
        val app = context.applicationContext as DeltaApplication
        val tmp = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input.buffered()).use { zip ->
                var e = zip.nextEntry
                while (e != null) {
                    val target = File(tmp, e.name)
                    if (!target.canonicalPath.startsWith(tmp.canonicalPath + File.separator)) {
                        throw SecurityException("entrada inválida no ZIP")
                    }
                    if (e.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        target.outputStream().use { zip.copyTo(it) }
                    }
                    e = zip.nextEntry
                }
            }
        }
        app.graph.closeDb()
        val dbFile = context.getDatabasePath(DeltaDatabase.NAME)
        File(dbFile.path + "-wal").delete()
        File(dbFile.path + "-shm").delete()
        File(tmp, "delta.db").copyTo(dbFile, overwrite = true)
        for (dir in listOf("photos", "gpx")) {
            val src = File(tmp, dir)
            if (src.exists()) src.copyRecursively(File(context.filesDir, dir), overwrite = true)
        }
        tmp.deleteRecursively()
        restart(context)
    }

    private fun restart(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }

    /** Backup automático numa pasta escolhida, mantendo as 4 cópias mais recentes. */
    suspend fun autoBackup(context: Context, treeUri: Uri) = withContext(Dispatchers.IO) {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: throw IllegalStateException("pasta indisponível")
        tree.findFile(fileName())?.delete()
        val file = tree.createFile("application/zip", fileName().removeSuffix(".zip"))
            ?: throw IllegalStateException("não foi possível criar o arquivo")
        context.contentResolver.openOutputStream(file.uri)?.use { export(context, it) }
        tree.listFiles()
            .filter { it.name?.startsWith("delta-backup-") == true }
            .sortedByDescending { it.name }
            .drop(4)
            .forEach { it.delete() }
    }
}
