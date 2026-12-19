package ua.helpradar.app.presentation.gatherings

import android.content.Context
import android.net.Uri
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ua.helpradar.app.MainDispatcherRule
import ua.helpradar.app.R
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.dto.CreatePaymentResponse
import ua.helpradar.app.data.network.dto.PaymentStatusResponse
import ua.helpradar.app.data.repository.GatheringRepository
import ua.helpradar.app.util.UiText

@OptIn(ExperimentalCoroutinesApi::class)
class GatheringDetailsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun sampleGathering(cardCollected: Int = 0) = GatheringItem(
        id = 9,
        title = "Збір",
        description = "Опис",
        category = "ЗСУ",
        currentAmount = 400,
        cardCollected = cardCollected,
        targetAmount = 1_000,
        jarUrl = "https://example.com",
        authorName = "Автор",
        authorInitials = "А",
        status = GatheringStatus.ACTIVE
    )

    @Test
    fun totalCollectedIncludesManualAndCardDonations() {
        val gathering = sampleGathering(cardCollected = 250)

        assertEquals(650, gathering.totalCollected)
        assertEquals(65, gathering.progressPercentage)
        assertEquals(100, sampleGathering(cardCollected = 800).copy(targetAmount = 1_000).progressPercentage)
    }

    @Test
    fun donationAmountMustBeAnIntegerWithinSupportedRange() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<GatheringRepository>()
        val viewModel = GatheringDetailsViewModel(repository)

        listOf("0", "1000000", "1.5", "abc").forEach { amount ->
            viewModel.onDonationAmountChange(amount)
            viewModel.submitCardDonation(9)
        }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.donationAmountError != null)
        coVerify(exactly = 0) { repository.createPayment(any(), any()) }

        viewModel.onDonationAmountChange("1")
        coEvery { repository.createPayment(9, 1) } returns
            Resource.Success(CreatePaymentResponse("invoice-1", "https://pay.example/invoice-1"))
        coEvery { repository.createPayment(9, 999_999) } returns
            Resource.Success(CreatePaymentResponse("invoice-max", "https://pay.example/max"))
        viewModel.submitCardDonation(9)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.donationAmountError)
        coVerify(exactly = 1) { repository.createPayment(9, 1) }

        viewModel.onDonationAmountChange("999999")
        viewModel.submitCardDonation(9)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.donationAmountError)
        coVerify(exactly = 1) { repository.createPayment(9, 999_999) }
    }

    @Test
    fun invoiceCreationStoresInvoiceAndCheckoutUrl() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<GatheringRepository>()
        coEvery { repository.createPayment(9, 200) } returns
            Resource.Success(CreatePaymentResponse("invoice-200", "https://pay.example/200"))
        val viewModel = GatheringDetailsViewModel(repository)

        viewModel.onDonationAmountChange("200")
        viewModel.submitCardDonation(9)
        advanceUntilIdle()

        assertEquals("invoice-200", viewModel.uiState.value.pendingInvoiceId)
        assertEquals("https://pay.example/200", viewModel.uiState.value.pendingPaymentUrl)
        assertFalse(viewModel.uiState.value.isStartingPayment)
    }

    @Test
    fun successfulPaymentRefreshesGatheringAndClearsPendingInvoice() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = mockk<GatheringRepository>()
            coEvery { repository.getPaymentStatus("invoice-1") } returns
                Resource.Success(PaymentStatusResponse("invoice-1", "success"))
            coEvery { repository.getGathering(9) } returns Resource.Success(sampleGathering(cardCollected = 100))
            val viewModel = GatheringDetailsViewModel(repository)

            viewModel.onDonationAmountChange("100")
            coEvery { repository.createPayment(9, 100) } returns
                Resource.Success(CreatePaymentResponse("invoice-1", "https://pay.example/1"))
            viewModel.submitCardDonation(9)
            advanceUntilIdle()
            viewModel.checkPendingPayment(9)
            advanceUntilIdle()

            assertEquals("success", viewModel.uiState.value.paymentStatus)
            assertNull(viewModel.uiState.value.pendingInvoiceId)
            assertEquals(100, viewModel.uiState.value.gathering?.cardCollected)
            coVerify(exactly = 1) { repository.getGathering(9) }
        }

    @Test
    fun processingPaymentIsRetriedUntilTerminalStatus() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<GatheringRepository>()
        coEvery { repository.getPaymentStatus("invoice-1") } returnsMany listOf(
            Resource.Success(PaymentStatusResponse("invoice-1", "processing")),
            Resource.Success(PaymentStatusResponse("invoice-1", "hold")),
            Resource.Success(PaymentStatusResponse("invoice-1", "failure"))
        )
        val viewModel = GatheringDetailsViewModel(repository)
        coEvery { repository.createPayment(9, 100) } returns
            Resource.Success(CreatePaymentResponse("invoice-1", "https://pay.example/1"))

        viewModel.submitCardDonation(9)
        advanceUntilIdle()
        viewModel.checkPendingPayment(9)
        advanceUntilIdle()

        assertEquals("failure", viewModel.uiState.value.paymentStatus)
        assertNull(viewModel.uiState.value.pendingInvoiceId)
        coVerify(exactly = 3) { repository.getPaymentStatus("invoice-1") }
    }

    @Test
    fun failureStatusStopsPolling() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<GatheringRepository>()
        coEvery { repository.getPaymentStatus("invoice-1") } returns
            Resource.Success(PaymentStatusResponse("invoice-1", "failure"))
        val viewModel = GatheringDetailsViewModel(repository)
        coEvery { repository.createPayment(9, 100) } returns
            Resource.Success(CreatePaymentResponse("invoice-1", "https://pay.example/1"))

        viewModel.submitCardDonation(9)
        advanceUntilIdle()
        viewModel.checkPendingPayment(9)
        advanceUntilIdle()

        assertEquals("failure", viewModel.uiState.value.paymentStatus)
        coVerify(exactly = 1) { repository.getPaymentStatus("invoice-1") }
    }

    @Test
    fun saveReportWithEmptyOrInvalidTextEmitsToastWithoutErrorScreen() =
        runTest(mainDispatcherRule.dispatcher) {
            val closedGathering = sampleGathering().copy(status = GatheringStatus.COMPLETED, isMine = true)
            val repository = mockk<GatheringRepository>()
            coEvery { repository.getGathering(9) } returns Resource.Success(closedGathering)
            val viewModel = GatheringDetailsViewModel(repository)

            viewModel.load(9)
            advanceUntilIdle()

            listOf("", "   ", "too short", "a".repeat(2_001)).forEach { invalidReport ->
                viewModel.onReportTextChange(invalidReport)
                viewModel.saveReport(9)

                assertEquals(
                    UiText.StringResource(R.string.gathering_report_length_error),
                    viewModel.uiState.value.toastMessage
                )
                assertNull(viewModel.uiState.value.errorMessage)
                assertEquals(closedGathering, viewModel.uiState.value.gathering)

                viewModel.consumeToastMessage()
                assertNull(viewModel.uiState.value.toastMessage)
            }
            coVerify(exactly = 0) { repository.saveReport(any(), any()) }
        }

    @Test
    fun saveReportSuccessAndErrorUseToastAndKeepGatheringVisible() =
        runTest(mainDispatcherRule.dispatcher) {
            val closedGathering = sampleGathering().copy(status = GatheringStatus.COMPLETED, isMine = true)
            val savedReport = "Куплено та передано все необхідне."
            val updatedGathering = closedGathering.copy(report = savedReport)
            val repository = mockk<GatheringRepository>()
            coEvery { repository.getGathering(9) } returns Resource.Success(closedGathering)
            coEvery { repository.saveReport(9, savedReport) } returnsMany listOf(
                Resource.Error.fromRes(R.string.error_validation_fields),
                Resource.Success(updatedGathering)
            )
            val viewModel = GatheringDetailsViewModel(repository)

            viewModel.load(9)
            advanceUntilIdle()
            viewModel.onReportTextChange("  $savedReport  ")

            viewModel.saveReport(9)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isSaving)
            assertNull(viewModel.uiState.value.errorMessage)
            assertEquals(closedGathering, viewModel.uiState.value.gathering)
            assertEquals(
                UiText.StringResource(R.string.error_validation_fields),
                viewModel.uiState.value.toastMessage
            )

            viewModel.consumeToastMessage()
            viewModel.saveReport(9)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isSaving)
            assertNull(viewModel.uiState.value.errorMessage)
            assertEquals(updatedGathering, viewModel.uiState.value.gathering)
            assertEquals(savedReport, viewModel.uiState.value.reportText)
            assertEquals(
                UiText.StringResource(R.string.gathering_report_saved),
                viewModel.uiState.value.toastMessage
            )
        }

    @Test
    fun actionAndRefreshErrorsUseToastWhileInitialLoadErrorUsesErrorMessage() =
        runTest(mainDispatcherRule.dispatcher) {
            val gathering = sampleGathering().copy(isMine = true)
            val repository = mockk<GatheringRepository>()
            val context = mockk<Context>(relaxed = true)
            val uri = mockk<Uri>(relaxed = true)
            coEvery { repository.getGathering(9) } returnsMany listOf(
                Resource.Error.fromRes(R.string.error_load_gathering),
                Resource.Success(gathering),
                Resource.Error.fromRes(R.string.error_load_gathering)
            )
            coEvery { repository.closeGathering(9) } returns Resource.Error.fromRes(R.string.error_close_gathering)
            coEvery { repository.deleteGathering(9) } returns Resource.Error.fromRes(R.string.error_delete_gathering)
            coEvery { repository.addPhoto(context, 9, uri, true) } returns
                Resource.Error.fromRes(R.string.error_upload_photo)
            coEvery { repository.removePhoto(9, 4) } returns Resource.Error.fromRes(R.string.error_delete_photo)

            val viewModel = GatheringDetailsViewModel(repository)

            // Initial load failure sets errorMessage because no gathering is loaded yet.
            viewModel.load(9)
            advanceUntilIdle()
            assertEquals(UiText.StringResource(R.string.error_load_gathering), viewModel.uiState.value.errorMessage)
            assertNull(viewModel.uiState.value.toastMessage)

            // Subsequent load succeeds and clears errorMessage.
            viewModel.load(9)
            advanceUntilIdle()
            assertEquals(gathering, viewModel.uiState.value.gathering)
            assertNull(viewModel.uiState.value.errorMessage)

            // Refresh failure keeps gathering visible and reports via toast.
            viewModel.load(9)
            advanceUntilIdle()
            assertEquals(gathering, viewModel.uiState.value.gathering)
            assertNull(viewModel.uiState.value.errorMessage)
            assertEquals(UiText.StringResource(R.string.error_load_gathering), viewModel.uiState.value.toastMessage)

            viewModel.close(9)
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.errorMessage)
            assertEquals(UiText.StringResource(R.string.error_close_gathering), viewModel.uiState.value.toastMessage)

            var deleted = false
            viewModel.delete(9) { deleted = true }
            advanceUntilIdle()
            assertFalse(deleted)
            assertNull(viewModel.uiState.value.errorMessage)
            assertEquals(UiText.StringResource(R.string.error_delete_gathering), viewModel.uiState.value.toastMessage)

            viewModel.addPhoto(context, 9, uri, report = true)
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.errorMessage)
            assertEquals(UiText.StringResource(R.string.error_upload_photo), viewModel.uiState.value.toastMessage)

            viewModel.removePhoto(9, 4)
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.errorMessage)
            assertEquals(UiText.StringResource(R.string.error_delete_photo), viewModel.uiState.value.toastMessage)
        }

    @Test
    fun closeDeleteAndPhotoActionsUpdateStateOnSuccess() =
        runTest(mainDispatcherRule.dispatcher) {
            val activeGathering = sampleGathering().copy(isMine = true)
            val closedGathering = activeGathering.copy(status = GatheringStatus.COMPLETED)
            val repository = mockk<GatheringRepository>()
            val context = mockk<Context>(relaxed = true)
            val uri = mockk<Uri>(relaxed = true)
            coEvery { repository.closeGathering(9) } returns Resource.Success(closedGathering)
            coEvery { repository.addPhoto(context, 9, uri, true) } returns Resource.Success(closedGathering)
            coEvery { repository.removePhoto(9, 4) } returns Resource.Success(Unit)
            coEvery { repository.getGathering(9) } returns Resource.Success(closedGathering)
            coEvery { repository.deleteGathering(9) } returns Resource.Success(Unit)

            val viewModel = GatheringDetailsViewModel(repository)

            viewModel.close(9)
            advanceUntilIdle()
            assertEquals(closedGathering, viewModel.uiState.value.gathering)
            assertFalse(viewModel.uiState.value.isSaving)

            viewModel.addPhoto(context, 9, uri, report = true)
            advanceUntilIdle()
            assertEquals(closedGathering, viewModel.uiState.value.gathering)
            assertFalse(viewModel.uiState.value.isSaving)

            viewModel.removePhoto(9, 4)
            advanceUntilIdle()
            assertEquals(closedGathering, viewModel.uiState.value.gathering)
            coVerify(exactly = 1) { repository.getGathering(9) }

            var deleted = false
            viewModel.delete(9) { deleted = true }
            advanceUntilIdle()
            assertTrue(deleted)
        }
}
