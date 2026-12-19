package ua.helpradar.app.presentation.gatherings

import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.util.UiText

data class GatheringDetailsUiState(
    val gathering: GatheringItem? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: UiText? = null,
    val toastMessage: UiText? = null,
    val reportText: String = "",
    val donationAmount: String = "100",
    val donationAmountError: UiText? = null,
    val isStartingPayment: Boolean = false,
    val paymentError: UiText? = null,
    val pendingInvoiceId: String? = null,
    val paymentStatus: String? = null,
    val pendingPaymentUrl: String? = null
)
