package sams.security.app.ui

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalContext

/**
 * Text a ViewModel or mapper hands to the UI (ADR 0008 Update M5). It names a string resource, so copy lives in
 * `strings.xml` and unit tests can check which message was chosen without depending on the English wording.
 * [Raw] is only for text that isn't the app's own copy: catalogue text, values read from the phone, Android's errors.
 */
@Immutable
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Plural(@PluralsRes val id: Int, val count: Int, val args: List<Any> = listOf(count)) : UiText
    data class Raw(val text: String) : UiText

    fun resolve(context: Context): String = when (this) {
        is Res -> context.getString(id, *args.map { it.resolveArg(context) }.toTypedArray())
        is Plural -> context.resources.getQuantityString(id, count, *args.map { it.resolveArg(context) }.toTypedArray())
        is Raw -> text
    }

    companion object {
        fun res(@StringRes id: Int, vararg args: Any): UiText = Res(id, args.toList())
        fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): UiText =
            Plural(id, count, if (args.isEmpty()) listOf(count) else args.toList())
    }
}

/** An argument may itself be [UiText], e.g. a status label inside a sentence. */
private fun Any.resolveArg(context: Context): Any = if (this is UiText) resolve(context) else this

@Composable
fun UiText.resolve(): String = resolve(LocalContext.current)
