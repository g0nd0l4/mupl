package org.mupl.app

import android.app.Application
import okhttp3.OkHttpClient
import org.mupl.app.backup.BackupManager
import org.mupl.app.library.LibraryStore
import org.mupl.app.save.TrackSaver
import org.mupl.app.source.SourceRegistry
import java.io.File
import java.util.concurrent.TimeUnit

/** 앱 전역 의존성. DI 프레임워크 없이 Application에서 직접 보관한다. */
class MuplApp : Application() {
    lateinit var http: OkHttpClient
        private set
    lateinit var library: LibraryStore
        private set
    lateinit var sources: SourceRegistry
        private set
    lateinit var saver: TrackSaver
        private set
    lateinit var backup: BackupManager
        private set

    val libraryDir: File by lazy { File(filesDir, "audio").apply { mkdirs() } }

    override fun onCreate() {
        super.onCreate()
        http = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .build()
                )
            }
            .build()
        library = LibraryStore(File(filesDir, "library.json"), libraryDir)
        sources = SourceRegistry(http)
        saver = TrackSaver(http, library, libraryDir, cacheDir)
        backup = BackupManager(this, library, libraryDir)
    }

    companion object {
        const val USER_AGENT = "mupl/0.1 (Android)"
    }
}
