package org.mupl.app.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.mupl.app.R
import org.mupl.app.i18n.LocalizedException
import org.mupl.app.i18n.UiText
import org.mupl.app.model.ResolvedList

/** 입력 문자열(URL, 단축 표기 등)을 트랙 목록으로 바꾸는 소스. */
interface Source {
    fun canHandle(input: String): Boolean
    suspend fun resolve(input: String): ResolvedList
}

class SourceException(text: UiText, cause: Throwable? = null) : LocalizedException(text, cause)

class SourceRegistry(http: OkHttpClient) {
    // 순서 중요: 구체적인 소스부터, 일반 URL 소스는 마지막
    val fourChan = FourChanSource(http)
    val vip = VipSource(http)
    private val playlistUrl = PlaylistUrlSource(http)
    private val all: List<Source> = listOf(fourChan, vip, playlistUrl)

    suspend fun resolve(input: String): ResolvedList {
        val trimmed = input.trim()
        val source = all.firstOrNull { it.canHandle(trimmed) }
            ?: throw SourceException(UiText.of(R.string.src_unsupported_input))
        return source.resolve(trimmed)
    }
}

internal suspend fun OkHttpClient.getText(url: String): String = withContext(Dispatchers.IO) {
    val req = Request.Builder().url(url).build()
    newCall(req).execute().use { res ->
        if (res.code == 404) throw SourceException(UiText.of(R.string.src_not_found, url))
        if (!res.isSuccessful) throw SourceException(UiText.of(R.string.src_http_error, res.code, url))
        res.body.string()
    }
}
