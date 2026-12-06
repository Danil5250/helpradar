package ua.helpradar.app.presentation.gatherings

import ua.helpradar.app.data.model.GatheringItem

data class GatheringDetailsUiState(
    val gathering: GatheringItem? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val reportText: String = "",
    val donationAmount: String = "100",
    val donationAmountError: String? = null,
    val isStartingPayment: Boolean = false,
    val paymentError: String? = null,
    val pendingInvoiceId: String? = null,
    val paymentStatus: String? = null,
    val pendingPaymentUrl: String? = null
)
