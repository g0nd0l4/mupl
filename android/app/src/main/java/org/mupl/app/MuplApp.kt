package org.mupl.app

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import org.mupl.app.backup.BackupManager
import org.mupl.app.catalog.KeywordStore
import org.mupl.app.library.LibraryStore
import org.mupl.app.save.TrackSaver
import org.mupl.app.settings.AppLocales
import org.mupl.app.settings.SettingsStore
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
    lateinit var keywords: KeywordStore
        private set
    lateinit var settings: SettingsStore
        private set

    val libraryDir: File by lazy { File(filesDir, "audio").apply { mkdirs() } }

    /**
     * 화면(ViewModel)보다 오래 살아야 하는 작업용: 저장 대기열, 스레드/카탈로그 불러오기.
     * viewModelScope에서 돌리면 뒤로가기로 Activity가 닫힐 때 취소된다.
     */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Android 12 이하에서 앱 안에서 고른 언어를 적용 (13+는 시스템이 처리). */
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocales.wrap(base))
    }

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
        settings = SettingsStore(this)
        saver = TrackSaver(http, library, libraryDir, cacheDir, keepOriginal = { settings.keepOriginal.value })
        backup = BackupManager(this, library, libraryDir)
        keywords = KeywordStore(this)
    }

    companion object {
        const val USER_AGENT = "mupl/0.1 (Android)"
    }
}
