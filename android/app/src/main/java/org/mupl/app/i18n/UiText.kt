package org.mupl.app.i18n

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import java.io.IOException

/**
 * Text that is resolved against string resources only when it is shown.
 *
 * Non-UI layers (sources, saver, backup) return [UiText] instead of a finished String, so
 * - they need no Context and stay unit-testable, and
 * - a message created before the user switches language is shown in the new language.
 *
 * Arguments may themselves be [UiText]; they are resolved recursively.
 */
sealed interface UiText {
    /** Literal text that is not translated (file names, server error messages). */
    data class Raw(val text: String) : UiText

    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText

    data class Plural(@PluralsRes val id: Int, val count: Int, val args: List<Any> = listOf(count)) : UiText

    fun resolve(res: Resources): String = when (this) {
        is Raw -> text
        is Res -> if (args.isEmpty()) res.getString(id) else res.getString(id, *resolveArgs(res, args))
        is Plural -> res.getQuantityString(id, count, *resolveArgs(res, args))
    }

    companion object {
        fun of(@StringRes id: Int, vararg args: Any): UiText = Res(id, args.toList())
        fun plural(@PluralsRes id: Int, count: Int): UiText = Plural(id, count)

        private fun resolveArgs(res: Resources, args: List<Any>): Array<Any> =
            args.map { if (it is UiText) it.resolve(res) else it }.toTypedArray()
    }
}

@Composable
fun UiText.asString(): String = resolve(LocalResources.current)

/** An exception whose user-facing message is a translatable [UiText]. */
open class LocalizedException(val text: UiText, cause: Throwable? = null) :
    IOException((text as? UiText.Raw)?.text ?: text.toString(), cause)

/** Message for any throwable: the translated text if it has one, otherwise its raw message. */
fun Throwable.toUiText(): UiText =
    (this as? LocalizedException)?.text ?: UiText.Raw(message ?: javaClass.simpleName)
