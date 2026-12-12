package ua.helpradar.app.data.network

import androidx.annotation.StringRes
import ua.helpradar.app.util.UiText

sealed class Resource<out T> {
    data class Success<out T>(val data: T) : Resource<T>()
    data class Error(
        val message: String,
        val code: Int? = null,
        val uiText: UiText = UiText.DynamicString(message)
    ) : Resource<Nothing>() {
        companion object {
            fun fromRes(
                @StringRes resId: Int,
                code: Int? = null,
                vararg args: Any
            ): Error = Error(
                message = "",
                code = code,
                uiText = UiText.StringResource(resId, args.toList())
            )

            fun fromUiText(
                uiText: UiText,
                code: Int? = null
            ): Error = Error(
                message = (uiText as? UiText.DynamicString)?.value.orEmpty(),
                code = code,
                uiText = uiText
            )
        }
    }
}
