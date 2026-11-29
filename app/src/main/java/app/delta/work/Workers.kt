package app.delta.work

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.delta.DeltaApplication
import app.delta.data.BackupManager
import app.delta.widget.NextTripWidget
import java.util.concurrent.TimeUnit

object Workers {
    fun schedule(context: Context) {
        val app = context.applicationContext as DeltaApplication
        val network = if (app.graph.settings.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val wm = WorkManager.getInstance(context)
        wm.enqueueUniquePeriodicWork(
            "refresh",
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<RefreshWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
                .build(),
        )
        wm.enqueueUniquePeriodicWork(
            "backup",
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<BackupWorker>(7, TimeUnit.DAYS).build(),
        )
    }
}

/** Atualiza câmbio e fichas dos países, limpa a lixeira e atualiza o widget. Uma vez por dia. */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = (applicationContext as DeltaApplication).graph
        try {
            graph.info.refreshRates()
        } catch (_: Exception) {
        }
        graph.vault.vault.countriesNow().forEach { c ->
            try {
                graph.info.refreshCountry(c.cca2)
            } catch (_: Exception) {
            }
        }
        graph.vault.purgeTrash()
        NextTripWidget.updateAll(applicationContext)
        return Result.success()
    }
}

/** Backup automático semanal na pasta escolhida nas Configurações. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = (applicationContext as DeltaApplication).graph
        val tree = graph.settings.autoBackupTreeUri ?: return Result.success()
        return try {
            BackupManager.autoBackup(applicationContext, Uri.parse(tree))
            graph.settings.lastAutoBackup = System.currentTimeMillis()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
