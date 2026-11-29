package app.delta

import android.app.Application
import app.delta.data.CountryRepository
import app.delta.data.FileStore
import app.delta.data.InfoRepository
import app.delta.data.Settings
import app.delta.data.VaultRepository
import app.delta.data.db.DeltaDatabase
import app.delta.work.Workers
import org.osmdroid.config.Configuration
import java.io.File

class DeltaApplication : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        Configuration.getInstance().apply {
            userAgentValue = "DeltaApp/1.0 (" + packageName + ")"
            osmdroidBasePath = File(filesDir, "osmdroid")
            osmdroidTileCache = File(filesDir, "osmdroid/tiles")
            tileFileSystemCacheMaxBytes = 600L * 1024 * 1024
            tileFileSystemCacheTrimBytes = 500L * 1024 * 1024
        }
        Workers.schedule(this)
    }
}

/** Objetos compartilhados do app (injeção de dependências manual). */
class AppGraph(app: Application) {
    var db: DeltaDatabase = DeltaDatabase.build(app)
        private set
    val countries = CountryRepository(app)
    val settings = Settings(app)
    val files = FileStore(app)
    val vault get() = VaultRepository(db)
    val info get() = InfoRepository(db.info(), countries, settings)

    /** Usado pela restauração de backup: fecha o banco antes de trocar o arquivo. */
    fun closeDb() = db.close()
}
