package org.mupl.app.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.mupl.app.model.ResolvedList
import java.io.IOException

/** 입력 문자열(URL, 단축 표기 등)을 트랙 목록으로 바꾸는 소스. */
interface Source {
    fun canHandle(input: String): Boolean
    suspend fun resolve(input: String): ResolvedList
}

class SourceException(message: String, cause: Throwable? = null) : IOException(message, cause)

class SourceRegistry(http: OkHttpClient) {
    // 순서 중요: 구체적인 소스부터, 일반 URL 소스는 마지막
    val fourChan = FourChanSource(http)
    val vip = VipSource(http)
    private val playlistUrl = PlaylistUrlSource(http)
    private val all: List<Source> = listOf(fourChan, vip, playlistUrl)

    suspend fun resolve(input: String): ResolvedList {
        val trimmed = input.trim()
        val source = all.firstOrNull { it.canHandle(trimmed) }
            ?: throw SourceException("지원하지 않는 입력입니다: 4chan 스레드 URL, vip:<이름>, 또는 http(s) 플레이리스트/오디오 URL")
        return source.resolve(trimmed)
    }
}

internal suspend fun OkHttpClient.getText(url: String): String = withContext(Dispatchers.IO) {
    val req = Request.Builder().url(url).build()
    newCall(req).execute().use { res ->
        if (res.code == 404) throw SourceException("찾을 수 없음 (404): $url")
        if (!res.isSuccessful) throw SourceException("HTTP ${res.code}: $url")
        res.body.string()
    }
}
