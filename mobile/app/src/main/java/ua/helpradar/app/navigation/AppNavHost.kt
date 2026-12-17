package ua.helpradar.app.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.repository.AuthRepository
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.presentation.auth.ForgotPasswordScreen
import ua.helpradar.app.presentation.auth.LoginScreen
import ua.helpradar.app.presentation.auth.RegisterScreen
import ua.helpradar.app.presentation.chat.ChatListScreen
import ua.helpradar.app.presentation.chat.ChatRoomScreen
import ua.helpradar.app.presentation.details.AnnouncementDetailsScreen
import ua.helpradar.app.presentation.feed.FeedScreen
import ua.helpradar.app.presentation.gatherings.CreateGatheringsScreen
import ua.helpradar.app.presentation.gatherings.GatheringDetailsScreen
import ua.helpradar.app.presentation.gatherings.GatheringsScreen
import ua.helpradar.app.presentation.gatherings.GatheringsViewModel
import ua.helpradar.app.presentation.gatherings.MyGatheringsScreen
import ua.helpradar.app.presentation.map.MapScreen
import ua.helpradar.app.presentation.profile.ProfileScreen
import ua.helpradar.app.presentation.profile.PublicProfileScreen
import ua.helpradar.app.presentation.request.CreateRequestScreen
import ua.helpradar.app.presentation.splash.SplashScreen
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import ua.helpradar.app.presentation.gatherings.GatheringJarIntroBottomSheet
import ua.helpradar.app.presentation.gatherings.GatheringJarIntroPrefs

@Composable
fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    val navigateToUserProfile: (Int) -> Unit = { targetUserId ->
        if (targetUserId == SessionManager.currentUserId) {
            navController.navigate(Screen.Profile.route)
        } else {
            navController.navigate(Screen.PublicProfile.createRoute(targetUserId))
        }
    }

    val navigateToChatRoom: (String) -> Unit = { channelId ->
        navController.navigate("chat_room/${Uri.encode(channelId)}")
    }

    val context = LocalContext.current
    var showGatheringJarIntro by remember { mutableStateOf(false) }
    var pendingCreateGatheringAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val requestCreateGathering: (GatheringsViewModel) -> Unit = { gatheringsVm ->
        val navigateToCreate = {
            gatheringsVm.beginCreateGathering()
            navController.navigate(Screen.CreateGathering.route)
        }
        val alreadyCreatedBefore = gatheringsVm.uiState.value.myGatherings.isNotEmpty()
        val alreadySeen = GatheringJarIntroPrefs.hasSeen(context, SessionManager.currentUserId)
        if (alreadyCreatedBefore || alreadySeen) {
            navigateToCreate()
        } else {
            pendingCreateGatheringAction = navigateToCreate
            showGatheringJarIntro = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route,
        enterTransition = { androidx.compose.animation.EnterTransition.None },
        exitTransition = { androidx.compose.animation.ExitTransition.None },
        popEnterTransition = { androidx.compose.animation.EnterTransition.None },
        popExitTransition = { androidx.compose.animation.ExitTransition.None },
        modifier = modifier
    ) {
        // Стартовий екран із лелекою
        composable(Screen.Splash.route) {
            SplashScreen(
                onSplashFinished = {
                    val nextScreen = if (SessionManager.isLoggedIn) {
                        Screen.Feed.route
                    } else {
                        Screen.Login.route
                    }
                    navController.navigate(nextScreen) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Login.route) {
            LoginScreen(
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                },
                onLoginSuccess = {
                    navController.navigate(Screen.Feed.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onNavigateToForgotPassword = {
                    navController.navigate(Screen.ForgotPassword.route)
                }
            )
        }

        composable(Screen.Register.route) {
            RegisterScreen(
                onNavigateToLogin = {
                    navController.popBackStack()
                },
                onRegistrationSuccess = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.ForgotPassword.route) {
            ForgotPasswordScreen(
                onNavigateBackToLogin = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Feed.route) {
            FeedScreen(
                onCreateRequestClick = {
                    navController.navigate(Screen.CreateRequest.route)
                },
                onEditClick = { item ->
                    ua.helpradar.app.presentation.request.CreateRequestViewModel.itemToEdit = item
                    navController.navigate(Screen.CreateRequest.route)
                },
                onProfileClick = {
                    navController.navigate(Screen.Profile.route)
                },
                onChatClick = {
                    navController.navigate("chat_list")
                },
                onGatheringsClick = {
                    navController.navigate(Screen.Gatherings.route)
                },
                onSignOutClick = {
                    ChatRepository.disconnect()
                    AuthRepository().logout()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onMapClick = { navController.navigate("map") },
                onAnnouncementClick = { id ->
                    navController.navigate("announcement_details/$id")
                },
                onAuthorClick = navigateToUserProfile
            )
        }

        composable(Screen.Gatherings.route) { backStackEntry ->
            val gatheringsVm: GatheringsViewModel = viewModel()
            GatheringsScreen(
                onNavigateToFeed = { navController.navigate(Screen.Feed.route) },
                onCreateGatheringClick = { requestCreateGathering(gatheringsVm) },
                onMapClick = { navController.navigate("map") },
                onChatClick = { navController.navigate("chat_list") },
                onProfileClick = { navController.navigate(Screen.Profile.route) },
                onSignOutClick = {
                    ChatRepository.disconnect()
                    AuthRepository().logout()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onGatheringClick = { id ->
                    navController.navigate(Screen.GatheringDetails.createRoute(id))
                },
                onOpenChat = navigateToChatRoom,
                lifecycleOwner = backStackEntry,
                viewModel = gatheringsVm
            )
        }

        composable(Screen.MyGatherings.route) {
            val gatheringsVm: GatheringsViewModel = viewModel()
            MyGatheringsScreen(
                onNavigateBack = { navController.popBackStack() },
                onCreateGatheringClick = {
                    gatheringsVm.beginCreateGathering()
                    navController.navigate(Screen.CreateGathering.route)
                },
                onProfileClick = { navController.navigate(Screen.Profile.route) },
                onGatheringClick = { id ->
                    navController.navigate(Screen.GatheringDetails.createRoute(id))
                },
                viewModel = gatheringsVm
            )
        }

        composable(Screen.CreateGathering.route) {
            val gatheringsVm: GatheringsViewModel = viewModel()
            CreateGatheringsScreen(
                onNavigateBack = { navController.popBackStack() },
                onGatheringCreated = { navController.popBackStack() },
                viewModel = gatheringsVm
            )
        }

        composable(
            route = Screen.GatheringDetails.route,
            arguments = listOf(navArgument("gatheringId") { type = NavType.IntType })
        ) { backStackEntry ->
            val gatheringId = backStackEntry.arguments?.getInt("gatheringId") ?: return@composable
            GatheringDetailsScreen(
                gatheringId = gatheringId,
                onNavigateBack = { navController.popBackStack() },
                onDeleted = {
                    navController.navigate(Screen.MyGatherings.route) {
                        popUpTo(Screen.Gatherings.route) { inclusive = false }
                    }
                },
                onEdit = { gathering ->
                    ua.helpradar.app.presentation.gatherings.GatheringsViewModel.itemToEdit = gathering
                    navController.navigate(Screen.CreateGathering.route)
                },
                onOpenChat = navigateToChatRoom
            )
        }

        composable(Screen.CreateRequest.route) {
            CreateRequestScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onRequestCreated = {
                    navController.navigate(Screen.Feed.route) {
                        popUpTo(Screen.Feed.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Profile.route) {
            ProfileScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onAnnouncementClick = { id ->
                    navController.navigate("announcement_details/$id")
                },
                onMyGatheringsClick = {
                    navController.navigate(Screen.MyGatherings.route)
                }
            )
        }

        composable(
            route = Screen.PublicProfile.route,
            arguments = listOf(navArgument("userId") { type = NavType.IntType })
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.getInt("userId") ?: return@composable
            PublicProfileScreen(
                userId = userId,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable("map") {
            MapScreen(
                onNavigateBack = { navController.popBackStack() },
                onAnnouncementClick = { announcementId ->
                    navController.navigate("announcement_details/$announcementId")
                }
            )
        }

        composable(
            route = "announcement_details/{id}",
            arguments = listOf(navArgument("id") { type = NavType.IntType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getInt("id") ?: 0
            AnnouncementDetailsScreen(
                announcementId = id,
                onNavigateBack = { navController.popBackStack() },
                onAuthorClick = navigateToUserProfile,
                onOpenChat = navigateToChatRoom
            )
        }

        composable("chat_list") {
            ChatListScreen(
                onNavigateBack = { navController.popBackStack() },
                onChannelClick = navigateToChatRoom
            )
        }

        composable(
            route = "chat_room/{channelId}",
            arguments = listOf(navArgument("channelId") { type = NavType.StringType })
        ) { backStackEntry ->
            val rawId = backStackEntry.arguments?.getString("channelId") ?: return@composable
            val channelId = Uri.decode(rawId)
            ChatRoomScreen(
                channelId = channelId,
                onNavigateBack = { navController.popBackStack() },
                onOpenAnnouncement = { announcementId ->
                    navController.navigate("announcement_details/$announcementId")
                }
            )
        }
    }

    if (showGatheringJarIntro) {
        GatheringJarIntroBottomSheet(
            onDismiss = {
                showGatheringJarIntro = false
                pendingCreateGatheringAction = null
            },
            onConfirm = {
                GatheringJarIntroPrefs.markSeen(context, SessionManager.currentUserId)
                showGatheringJarIntro = false
                val action = pendingCreateGatheringAction
                pendingCreateGatheringAction = null
                action?.invoke()
            }
        )
    }
}