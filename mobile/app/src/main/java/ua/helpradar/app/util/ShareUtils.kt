package ua.helpradar.app.util

import android.content.Context
import android.content.Intent
import ua.helpradar.app.R
import ua.helpradar.app.presentation.feed.AnnouncementItem
import ua.helpradar.app.presentation.feed.AnnouncementType

object ShareUtils {

    /**
     * Формує текст для поширення за вимогами SRS 3.2.24.3:
     * - Заголовок, категорія, приблизна локація/відстань
     * - Посилання на веб-сторінку оголошення
     * - Захист приватності: точна адреса і телефон НЕ включаються.
     */
    fun shareAnnouncement(context: Context, item: AnnouncementItem) {
        val typeLabel = context.getString(
            if (item.type == AnnouncementType.OFFER) R.string.type_help_offer else R.string.type_help_request
        )
        val urgentTag = if (item.isUrgent) " ${context.getString(R.string.share_urgent_tag)}" else ""
        val localizedCategory = CategoryLocalization.localize(context, item.categoryName)
        val authorLabel = item.authorName.ifBlank { context.getString(R.string.common_user) }
        val webUrl = "https://helpradar.ua/announcements/${item.id}"

        val shareText = context.getString(
            R.string.share_announcement_template,
            typeLabel,
            urgentTag,
            item.title,
            localizedCategory,
            authorLabel,
            webUrl
        )

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, shareText)
            putExtra(Intent.EXTRA_SUBJECT, item.title)
            type = "text/plain"
        }

        val shareIntent = Intent.createChooser(sendIntent, context.getString(R.string.details_share_chooser))
        context.startActivity(shareIntent)
    }
}
