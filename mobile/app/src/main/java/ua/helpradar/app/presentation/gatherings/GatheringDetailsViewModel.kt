package ua.helpradar.app.presentation.gatherings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.repository.GatheringRepository

class GatheringDetailsViewModel(
    private val repository: GatheringRepository = GatheringRepository()
) : ViewModel() {
    private val _uiState = MutableStateFlow(GatheringDetailsUiState())
    val uiState: StateFlow<GatheringDetailsUiState> = _uiState.asStateFlow()

    fun load(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.getGathering(id)) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        gathering = result.data,
                        reportText = result.data.report.orEmpty(),
                        isLoading = false
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    fun close(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val result = repository.closeGathering(id)) {
                is Resource.Success -> _uiState.update {
                    it.copy(gathering = result.data, isSaving = false)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    fun delete(id: Int, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val result = repository.deleteGathering(id)) {
                is Resource.Success -> onDeleted()
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    fun onReportTextChange(value: String) {
        _uiState.update { it.copy(reportText = value) }
    }

    fun saveReport(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val result = repository.saveReport(id, _uiState.value.reportText)) {
                is Resource.Success -> _uiState.update {
                    it.copy(gathering = result.data, isSaving = false)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    fun addPhoto(context: Context, id: Int, uri: Uri, report: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val result = repository.addPhoto(context, id, uri, report)) {
                is Resource.Success -> _uiState.update {
                    it.copy(gathering = result.data, isSaving = false)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    fun removePhoto(id: Int, photoId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val result = repository.removePhoto(id, photoId)) {
                is Resource.Success -> load(id)
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }
}
