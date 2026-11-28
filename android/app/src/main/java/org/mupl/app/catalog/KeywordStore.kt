package org.mupl.app.catalog

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 사용자 키워드와 마지막으로 본 보드를 SharedPreferences에 보관. */
class KeywordStore(context: Context) {
    private val prefs = context.getSharedPreferences("catalog", Context.MODE_PRIVATE)

    private val _custom = MutableStateFlow(load())
    val custom: StateFlow<List<String>> = _custom.asStateFlow()

    var board: String
        get() = prefs.getString("board", "wsg") ?: "wsg"
        set(value) { prefs.edit().putString("board", value).apply() }

    private fun load(): List<String> =
        prefs.getString("custom", null)?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()

    private fun save(list: List<String>) {
        _custom.value = list
        prefs.edit().putString("custom", list.joinToString("\n")).apply()
    }

    fun add(text: String) {
        val t = text.trim().replace('\n', ' ')
        if (t.isEmpty() || _custom.value.any { it.equals(t, ignoreCase = true) }) return
        save(_custom.value + t)
    }

    fun remove(text: String) = save(_custom.value.filterNot { it.equals(text, ignoreCase = true) })
}
