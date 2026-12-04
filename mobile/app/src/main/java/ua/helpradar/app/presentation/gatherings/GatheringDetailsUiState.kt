package ua.helpradar.app.presentation.gatherings

import ua.helpradar.app.data.model.GatheringItem

data class GatheringDetailsUiState(
    val gathering: GatheringItem? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val reportText: String = ""
)
