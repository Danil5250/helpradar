package ua.helpradar.app.presentation.gatherings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.helpradar.app.R
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.repository.GatheringRepository
import ua.helpradar.app.util.UiText

class GatheringDetailsViewModel(
    private val repository: GatheringRepository = GatheringRepository()
) : ViewModel() {
    private val _uiState = MutableStateFlow(GatheringDetailsUiState())
    val uiState: StateFlow<GatheringDetailsUiState> = _uiState.asStateFlow()
    private var paymentPollingJob: Job? = null

    fun load(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.gathering == null, errorMessage = null) }
            when (val result = repository.getGathering(id)) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        gathering = result.data,
                        reportText = result.data.report.orEmpty(),
                        isLoading = false,
                        errorMessage = null
                    )
                }
                is Resource.Error -> _uiState.update {
                    if (it.gathering != null) {
                        it.copy(isLoading = false, toastMessage = result.uiText)
                    } else {
                        it.copy(isLoading = false, errorMessage = result.uiText)
                    }
                }
            }
        }
    }

    fun close(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val result = repository.closeGathering(id)) {
                is Resource.Success -> _uiState.update {
                    it.copy(gathering = result.data, isSaving = false)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, toastMessage = result.uiText)
                }
            }
        }
    }

    fun delete(id: Int, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val result = repository.deleteGathering(id)) {
                is Resource.Success -> onDeleted()
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, toastMessage = result.uiText)
                }
            }
        }
    }

    fun onReportTextChange(value: String) {
        _uiState.update { it.copy(reportText = value) }
    }

    fun onDonationAmountChange(value: String) {
        _uiState.update { it.copy(donationAmount = value, donationAmountError = null) }
    }

    fun consumePendingPaymentUrl() {
        _uiState.update { it.copy(pendingPaymentUrl = null) }
    }

    fun consumeToastMessage() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun onPaymentLaunchError(message: UiText) {
        _uiState.update { it.copy(paymentError = message) }
    }

    fun submitCardDonation(gatheringId: Int) {
        val amountText = _uiState.value.donationAmount
        val amount = amountText.toIntOrNull()
        if (amount == null || amount !in 1..999_999) {
            _uiState.update {
                it.copy(donationAmountError = UiText.StringResource(R.string.gathering_donation_amount_error))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isStartingPayment = true,
                    donationAmountError = null,
                    paymentError = null
                )
            }
            when (val result = repository.createPayment(gatheringId, amount)) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        isStartingPayment = false,
                        pendingInvoiceId = result.data.invoiceId,
                        pendingPaymentUrl = result.data.pageUrl,
                        paymentStatus = null,
                        paymentError = null
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isStartingPayment = false, paymentError = result.uiText)
                }
            }
        }
    }

    fun checkPendingPayment(gatheringId: Int) {
        paymentPollingJob?.cancel()
        val invoiceId = _uiState.value.pendingInvoiceId ?: return
        paymentPollingJob = viewModelScope.launch {
            _uiState.update { it.copy(paymentStatus = "checking", paymentError = null) }
            repeat(5) { attempt ->
                when (val result = repository.getPaymentStatus(invoiceId)) {
                    is Resource.Success -> {
                        val status = result.data.status
                        when (status) {
                            "success", "reversed", "failure", "expired" -> {
                                _uiState.update {
                                    it.copy(
                                        paymentStatus = status,
                                        pendingInvoiceId = null
                                    )
                                }
                                if (status == "success" || status == "reversed") load(gatheringId)
                                return@launch
                            }
                            "created", "processing", "hold" -> {
                                _uiState.update { it.copy(paymentStatus = status) }
                                if (attempt < 4) delay(2_000)
                            }
                            else -> {
                                _uiState.update {
                                    it.copy(paymentStatus = "unknown", pendingInvoiceId = invoiceId)
                                }
                                return@launch
                            }
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(paymentStatus = "unknown", pendingInvoiceId = invoiceId)
                        }
                        return@launch
                    }
                }
            }
        }
    }

    fun saveReport(id: Int) {
        val trimmedReport = _uiState.value.reportText.trim()
        if (trimmedReport.length !in REPORT_MIN_LENGTH..REPORT_MAX_LENGTH) {
            _uiState.update {
                it.copy(toastMessage = UiText.StringResource(R.string.gathering_report_length_error))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val result = repository.saveReport(id, trimmedReport)) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        gathering = result.data,
                        reportText = result.data.report.orEmpty(),
                        isSaving = false,
                        toastMessage = UiText.StringResource(R.string.gathering_report_saved)
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, toastMessage = result.uiText)
                }
            }
        }
    }

    fun addPhoto(context: Context, id: Int, uri: Uri, report: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val result = repository.addPhoto(context, id, uri, report)) {
                is Resource.Success -> _uiState.update {
                    it.copy(gathering = result.data, isSaving = false)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, toastMessage = result.uiText)
                }
            }
        }
    }

    fun removePhoto(id: Int, photoId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val result = repository.removePhoto(id, photoId)) {
                is Resource.Success -> load(id)
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, toastMessage = result.uiText)
                }
            }
        }
    }

    companion object {
        private const val REPORT_MIN_LENGTH = 10
        private const val REPORT_MAX_LENGTH = 2_000
    }
}
