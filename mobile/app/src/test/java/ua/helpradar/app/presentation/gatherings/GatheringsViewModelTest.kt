package ua.helpradar.app.presentation.gatherings

import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ua.helpradar.app.MainDispatcherRule
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.dto.CategoryDto
import ua.helpradar.app.data.repository.GatheringRepository
import ua.helpradar.app.data.repository.PagedGatheringsResult
import ua.helpradar.app.data.repository.ProfileRepository

@OptIn(ExperimentalCoroutinesApi::class)
class GatheringsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val sampleItems = listOf(
        GatheringItem(
            id = 1, title = "Тепловізор для 92 бригади",
            description = "Збираємо на прилад нічного бачення", category = "ЗСУ",
            currentAmount = 38400, targetAmount = 48000, jarUrl = "send.monobank.ua/92brigade",
            authorName = "Аня С.", authorInitials = "АС", status = GatheringStatus.URGENT
        ),
        GatheringItem(
            id = 2, title = "Аптечки для волонтерів",
            description = "Завершений збір", category = "Медицина",
            currentAmount = 20000, targetAmount = 20000, jarUrl = "send.monobank.ua/medkits",
            authorName = "Олег К.", authorInitials = "ОК", status = GatheringStatus.COMPLETED
        ),
        GatheringItem(
            id = 101, title = "Збір на рації для підрозділу",
            description = "Закупівля радіостанцій", category = "ЗСУ",
            currentAmount = 72400, targetAmount = 100000, jarUrl = "send.monobank.ua/radios",
            authorName = "Я", authorInitials = "Я", status = GatheringStatus.ACTIVE, isMine = true
        ),
        GatheringItem(
            id = 102, title = "Павербанки для медиків",
            description = "Джерела живлення", category = "Медицина",
            currentAmount = 38200, cardCollected = 200, targetAmount = 40000, jarUrl = "send.monobank.ua/powerbanks",
            authorName = "Я", authorInitials = "Я", status = GatheringStatus.NEARLY_DONE, isMine = true
        )
    )

    private fun repositoryMock(): GatheringRepository {
        val repository = mockk<GatheringRepository>()
        coEvery { repository.getGatherings(any(), any()) } returns Resource.Success(
            PagedGatheringsResult(sampleItems, 1, false, 2)
        )
        coEvery { repository.getMyGatherings() } returns Resource.Success(sampleItems.filter { it.isMine })
        coEvery { repository.getCategories() } returns Resource.Success(
            listOf(CategoryDto(1, "ЗСУ"), CategoryDto(2, "Медицина"))
        )
        return repository
    }

    private fun profileMock(): ProfileRepository = mockk<ProfileRepository>().also {
        coEvery { it.getProfile() } returns Resource.Error("Offline")
    }

    @Test
    fun initialStateLoadsGatheringsAndCalculatesTotals() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = GatheringsViewModel(repositoryMock(), profileMock())
        advanceUntilIdle()

        // За замовчуванням у публічній стрічці відображаються лише чужі збори (isMine = false)
        assertEquals(listOf(1), viewModel.uiState.value.gatherings.map { it.id })

        viewModel.onToggleOnlyMine(true)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.gatherings.isEmpty())
        assertEquals(2, viewModel.uiState.value.myGatherings.size)
        assertEquals(110800, viewModel.uiState.value.totalCollectedAmount)
        assertEquals(2, viewModel.uiState.value.activeCampaignsCount)
    }

    @Test
    fun searchFilterAndSortingWork() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = GatheringsViewModel(repositoryMock(), profileMock())
        advanceUntilIdle()

        viewModel.onSearchQueryChange(" тепловізор ")
        assertEquals(1, viewModel.uiState.value.gatherings.size)
        assertEquals(1, viewModel.uiState.value.gatherings.first().id)

        viewModel.onSearchQueryChange("")
        viewModel.applyDrawerFilters(category = "ЗСУ", onlyMine = false)
        assertTrue(viewModel.uiState.value.gatherings.all { it.category == "ЗСУ" && !it.isMine })

        viewModel.onSortSelect(GatheringSortOption.URGENT)
        advanceUntilIdle()
        assertEquals(GatheringSortOption.URGENT, viewModel.getSelectedSort())

        viewModel.resetDrawerFilters()
        assertEquals(null, viewModel.uiState.value.selectedCategory)
        assertFalse(viewModel.uiState.value.onlyMine)
    }

    @Test
    fun validationFailsForEmptyRequiredFields() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = GatheringsViewModel(repositoryMock(), profileMock())
        advanceUntilIdle()
        viewModel.submitCreateGathering()

        assertNotNull(viewModel.uiState.value.createTitleError)
        assertNotNull(viewModel.uiState.value.createTargetAmountError)
        assertNotNull(viewModel.uiState.value.createJarUrlError)
    }

    @Test
    fun successfulGatheringCreationUsesSelectedCategoryId() = runTest(mainDispatcherRule.dispatcher) {
        val repository = repositoryMock()
        coEvery {
            repository.createGathering(
                title = any(), description = any(), targetAmount = 120000,
                jarUrl = any(), categoryId = 1, whoNeedsHelp = any(),
                whereSpent = any(), collected = any(), isUrgent = any()
            )
        } returns Resource.Success(
            GatheringItem(
                id = 103, title = "Дрони для розвідки", description = "Терміновий збір",
                category = "ЗСУ", currentAmount = 0, targetAmount = 120000,
                jarUrl = "send.monobank.ua/drones", authorName = "Я", authorInitials = "Я",
                status = GatheringStatus.ACTIVE, isMine = true
            )
        )
        val viewModel = GatheringsViewModel(repository, profileMock())
        advanceUntilIdle()

        viewModel.onCreateTitleChange("Дрони для розвідки")
        viewModel.onCreateDescriptionChange("Терміновий збір на FPV дрони")
        viewModel.onCreateWhoNeedsHelpChange("Розвідпідрозділ")
        viewModel.onCreateWhereSpentChange("На FPV дрони")
        viewModel.onCreateTargetAmountChange("120000")
        viewModel.onCreateJarUrlChange("send.monobank.ua/drones")
        viewModel.onCreateCategorySelect(CategoryDto(1, "ЗСУ"))
        viewModel.submitCreateGathering()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.createSuccess)
    }

    @Test
    fun allTabExcludesCompletedGatheringsWhileCompletedTabShowsThem() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = GatheringsViewModel(repositoryMock(), profileMock())
        advanceUntilIdle()

        // "All" tab (selectedStatusFilter == null) excludes COMPLETED gatherings
        assertEquals(listOf(1), viewModel.uiState.value.gatherings.map { it.id })

        // "Completed" tab shows COMPLETED gatherings
        viewModel.selectTab(onlyMine = false, statusFilter = GatheringStatus.COMPLETED)
        advanceUntilIdle()
        assertEquals(listOf(2), viewModel.uiState.value.gatherings.map { it.id })

        // Returning to "All" tab excludes COMPLETED gatherings again
        viewModel.selectTab(onlyMine = false, statusFilter = null)
        advanceUntilIdle()
        assertEquals(listOf(1), viewModel.uiState.value.gatherings.map { it.id })
    }
}