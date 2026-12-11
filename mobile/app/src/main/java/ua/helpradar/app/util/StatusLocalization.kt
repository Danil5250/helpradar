package ua.helpradar.app.util

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ua.helpradar.app.R
import ua.helpradar.app.data.model.GatheringStatus
import java.util.Locale

object StatusLocalization {

    @StringRes
    fun announcementStatusResId(status: String?): Int? = when (status?.trim()?.lowercase(Locale.ROOT)) {
        null, "", "active", "активно", "активне" -> R.string.status_active
        "inprogress", "in_progress", "у процесі" -> R.string.status_in_progress
        "completed", "виконано" -> R.string.status_completed
        "hidden", "приховано" -> R.string.status_hidden
        "closed", "закрито", "закрите" -> R.string.status_closed
        "resolved", "вирішено", "вирішене" -> R.string.status_resolved
        "deleted", "видалено", "видалене" -> R.string.status_deleted
        else -> null
    }

    @Composable
    fun announcementStatus(status: String?): String {
        val resId = announcementStatusResId(status)
        return if (resId != null) stringResource(resId) else status?.trim().orEmpty()
    }

    fun announcementStatus(context: Context, status: String?): String {
        val resId = announcementStatusResId(status)
        return if (resId != null) context.getString(resId) else status?.trim().orEmpty()
    }

    @StringRes
    fun gatheringStatusResId(status: GatheringStatus): Int = when (status) {
        GatheringStatus.URGENT -> R.string.gathering_status_urgent
        GatheringStatus.ACTIVE -> R.string.gathering_status_active
        GatheringStatus.NEARLY_DONE -> R.string.gathering_status_nearly_done
        GatheringStatus.COMPLETED -> R.string.gathering_status_completed
    }

    @Composable
    fun gatheringStatus(status: GatheringStatus): String = stringResource(gatheringStatusResId(status))

    @StringRes
    fun helpConnectionStatusResId(status: String?): Int? = when (status?.trim()?.lowercase(Locale.ROOT)) {
        "pending" -> R.string.help_status_pending
        "accepted", "in_progress", "inprogress" -> R.string.help_status_in_progress
        "completed" -> R.string.help_status_completed
        "declined", "rejected" -> R.string.help_status_declined
        "withdrawn" -> R.string.help_status_withdrawn
        "cancelled", "canceled" -> R.string.help_status_cancelled
        else -> null
    }

    @Composable
    fun helpConnectionStatus(status: String): String {
        val resId = helpConnectionStatusResId(status)
        return if (resId != null) stringResource(resId) else status
    }

    @StringRes
    fun helpActionResId(action: String): Int? = when (action.trim().lowercase(Locale.ROOT)) {
        "accept" -> R.string.help_action_accept
        "complete" -> R.string.help_action_complete
        "decline" -> R.string.help_action_decline
        "withdraw" -> R.string.help_action_withdraw
        "cancel" -> R.string.help_action_cancel
        else -> null
    }

    @Composable
    fun helpAction(action: String): String {
        val resId = helpActionResId(action)
        return if (resId != null) stringResource(resId) else action
    }

    @StringRes
    fun paymentStatusMessageResId(status: String): Int = when (status.trim().lowercase(Locale.ROOT)) {
        "checking" -> R.string.gathering_payment_checking
        "created", "processing", "hold" -> R.string.gathering_payment_pending
        "success" -> R.string.gathering_payment_paid
        "failure", "expired" -> R.string.gathering_payment_failed
        "reversed" -> R.string.gathering_payment_reversed
        else -> R.string.gathering_payment_unknown
    }

    @StringRes
    fun supportTypeResId(type: String): Int? = when (type.trim().lowercase(Locale.ROOT)) {
        "psychological", "психологічна допомога", "psychological help" -> R.string.support_psychological
        "humanitarian", "гуманітарна допомога", "humanitarian help" -> R.string.support_humanitarian
        "informational", "інформаційна допомога", "informational help" -> R.string.support_informational
        "material", "матеріальна допомога", "material help" -> R.string.support_material
        else -> null
    }

    @Composable
    fun supportType(type: String): String {
        val resId = supportTypeResId(type)
        return if (resId != null) stringResource(resId) else type
    }

    @StringRes
    fun workingDayResId(day: String): Int? = when (day.trim().lowercase(Locale.ROOT)) {
        "monday", "понеділок" -> R.string.day_monday
        "tuesday", "вівторок" -> R.string.day_tuesday
        "wednesday", "середа" -> R.string.day_wednesday
        "thursday", "четвер" -> R.string.day_thursday
        "friday", "п'ятниця" -> R.string.day_friday
        "saturday", "субота" -> R.string.day_saturday
        "sunday", "неділя" -> R.string.day_sunday
        else -> null
    }

    @Composable
    fun workingDay(day: String): String {
        val resId = workingDayResId(day)
        return if (resId != null) stringResource(resId) else day
    }
}
