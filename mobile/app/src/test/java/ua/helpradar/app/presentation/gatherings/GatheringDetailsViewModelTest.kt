package ua.helpradar.app.presentation.gatherings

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
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.dto.CreatePaymentResponse
import ua.helpradar.app.data.network.dto.PaymentStatusResponse
import ua.helpradar.app.data.repository.GatheringRepository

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
}
