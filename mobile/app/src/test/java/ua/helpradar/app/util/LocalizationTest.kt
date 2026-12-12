package ua.helpradar.app.util

import android.content.Context
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.helpradar.app.R
import ua.helpradar.app.data.model.GatheringStatus

class LocalizationTest {

    @Test
    fun categoryLocalizationMapsIdsAndBothLanguageNames() {
        assertEquals(R.string.category_food_water, CategoryLocalization.resIdFor(null, 1))
        assertEquals(R.string.category_medicine_healthcare, CategoryLocalization.resIdFor("Medicine & Healthcare"))
        assertEquals(R.string.category_medicine_healthcare, CategoryLocalization.resIdFor("ліки та медична допомога"))
        assertEquals(R.string.category_other_mutual_aid, CategoryLocalization.resIdFor("Other Mutual Aid"))
        assertEquals(R.string.category_other_mutual_aid, CategoryLocalization.resIdFor(null, 11))
        assertNull(CategoryLocalization.resIdFor("Custom Unknown Category"))
        assertNull(CategoryLocalization.resIdFor("   "))
    }

    @Test
    fun categoryLocalizationResolvesContextAndMatchesBilingualSearchQueries() {
        val context = mockk<Context>()
        every { context.getString(R.string.category_food_water) } returns "Food & Water"

        assertEquals("Food & Water", CategoryLocalization.localize(context, "Food & Water", 1))
        assertEquals("Custom", CategoryLocalization.localize(context, " Custom "))

        assertTrue(CategoryLocalization.matchesQuery("Food & Water", "їжа"))
        assertTrue(CategoryLocalization.matchesQuery("Food & Water", "water"))
        assertTrue(CategoryLocalization.matchesQuery("Їжа та вода", "food"))
        assertFalse(CategoryLocalization.matchesQuery("Food & Water", "medicine"))
    }

    @Test
    fun statusLocalizationMapsAnnouncementGatheringHelpPaymentSupportAndDays() {
        assertEquals(R.string.status_active, StatusLocalization.announcementStatusResId("Active"))
        assertEquals(R.string.status_active, StatusLocalization.announcementStatusResId(null))
        assertEquals(R.string.status_in_progress, StatusLocalization.announcementStatusResId("InProgress"))
        assertEquals(R.string.status_closed, StatusLocalization.announcementStatusResId("Closed"))
        assertEquals(R.string.status_resolved, StatusLocalization.announcementStatusResId("Resolved"))
        assertEquals(R.string.status_deleted, StatusLocalization.announcementStatusResId("Deleted"))
        assertNull(StatusLocalization.announcementStatusResId("CustomStatus"))

        assertEquals(R.string.gathering_status_urgent, StatusLocalization.gatheringStatusResId(GatheringStatus.URGENT))
        assertEquals(R.string.gathering_status_active, StatusLocalization.gatheringStatusResId(GatheringStatus.ACTIVE))
        assertEquals(R.string.gathering_status_nearly_done, StatusLocalization.gatheringStatusResId(GatheringStatus.NEARLY_DONE))
        assertEquals(R.string.gathering_status_completed, StatusLocalization.gatheringStatusResId(GatheringStatus.COMPLETED))

        assertEquals(R.string.help_status_pending, StatusLocalization.helpConnectionStatusResId("pending"))
        assertEquals(R.string.help_status_in_progress, StatusLocalization.helpConnectionStatusResId("in_progress"))
        assertEquals(R.string.help_status_completed, StatusLocalization.helpConnectionStatusResId("completed"))
        assertEquals(R.string.help_status_declined, StatusLocalization.helpConnectionStatusResId("rejected"))
        assertEquals(R.string.help_status_withdrawn, StatusLocalization.helpConnectionStatusResId("withdrawn"))
        assertEquals(R.string.help_status_cancelled, StatusLocalization.helpConnectionStatusResId("canceled"))

        assertEquals(R.string.help_action_accept, StatusLocalization.helpActionResId("accept"))
        assertEquals(R.string.help_action_complete, StatusLocalization.helpActionResId("complete"))
        assertEquals(R.string.help_action_decline, StatusLocalization.helpActionResId("decline"))
        assertEquals(R.string.help_action_withdraw, StatusLocalization.helpActionResId("withdraw"))
        assertEquals(R.string.help_action_cancel, StatusLocalization.helpActionResId("cancel"))

        assertEquals(R.string.gathering_payment_checking, StatusLocalization.paymentStatusMessageResId("checking"))
        assertEquals(R.string.gathering_payment_pending, StatusLocalization.paymentStatusMessageResId("processing"))
        assertEquals(R.string.gathering_payment_paid, StatusLocalization.paymentStatusMessageResId("success"))
        assertEquals(R.string.gathering_payment_failed, StatusLocalization.paymentStatusMessageResId("failure"))
        assertEquals(R.string.gathering_payment_reversed, StatusLocalization.paymentStatusMessageResId("reversed"))
        assertEquals(R.string.gathering_payment_unknown, StatusLocalization.paymentStatusMessageResId("mystery"))

        assertEquals(R.string.support_psychological, StatusLocalization.supportTypeResId("psychological"))
        assertEquals(R.string.support_humanitarian, StatusLocalization.supportTypeResId("humanitarian"))
        assertEquals(R.string.day_monday, StatusLocalization.workingDayResId("Monday"))
        assertEquals(R.string.day_friday, StatusLocalization.workingDayResId("Friday"))
    }

    @Test
    fun localeManagerNormalizesUkrainianAndEnglishTags() {
        assertEquals(LocaleManager.LANG_UK, LocaleManager.normalizeLanguage("uk"))
        assertEquals(LocaleManager.LANG_UK, LocaleManager.normalizeLanguage("uk-UA"))
        assertEquals(LocaleManager.LANG_UK, LocaleManager.normalizeLanguage("ua"))
        assertEquals(LocaleManager.LANG_EN, LocaleManager.normalizeLanguage("en"))
        assertEquals(LocaleManager.LANG_EN, LocaleManager.normalizeLanguage("en-US"))
        assertEquals(LocaleManager.LANG_EN, LocaleManager.normalizeLanguage("de"))
        assertEquals("uk", LocaleManager.localeForTag("uk").language)
        assertEquals("en", LocaleManager.localeForTag("en").language)
    }

    @Test
    fun uiTextResolvesNestedAndDynamicStrings() {
        val context = mockk<Context>()
        every { context.getString(R.string.error_unknown) } returns "unknown error"
        every { context.getString(R.string.error_server_connection_detail, "unknown error") } returns
            "Connection error: unknown error"

        val nested = UiText.StringResource(
            R.string.error_server_connection_detail,
            UiText.StringResource(R.string.error_unknown)
        )
        assertEquals("Connection error: unknown error", nested.asString(context))
        assertEquals("Raw", UiText.DynamicString("Raw").asString(context))
    }

    @Test
    fun mapNavigationUtilsFormatsDistanceAndDurationAsUiText() {
        assertEquals(
            UiText.StringResource(R.string.distance_meters, 450),
            MapNavigationUtils.formatDistanceText(450f)
        )
        assertEquals(
            UiText.StringResource(R.string.distance_km_decimal, 2.5f),
            MapNavigationUtils.formatDistanceText(2500f)
        )
        assertEquals(
            UiText.StringResource(R.string.distance_km_int, 15),
            MapNavigationUtils.formatDistanceText(15_000f)
        )
        assertEquals(
            UiText.StringResource(R.string.duration_minutes_approx, 25),
            MapNavigationUtils.formatDurationMinutesText(25)
        )
        assertEquals(
            UiText.StringResource(R.string.duration_hours_approx, 2),
            MapNavigationUtils.formatDurationMinutesText(120)
        )
        assertEquals(
            UiText.StringResource(R.string.duration_hours_minutes_approx, 1, 35),
            MapNavigationUtils.formatDurationMinutesText(95)
        )
    }
}
