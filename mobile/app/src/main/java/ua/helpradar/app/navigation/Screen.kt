package ua.helpradar.app.navigation

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Login : Screen("login")
    object Register : Screen("register")
    object ForgotPassword : Screen("forgot_password")
    object Feed : Screen("feed")
    object CreateRequest : Screen("create_request")
    object Profile : Screen("profile")
    object Gatherings : Screen("gatherings")
    object MyGatherings : Screen("my_gatherings")
    object CreateGathering : Screen("create_gathering")
    data object GatheringDetails : Screen("gathering_details/{gatheringId}") {
        fun createRoute(gatheringId: Int) = "gathering_details/$gatheringId"
    }

    data object PublicProfile : Screen("public_profile/{userId}") {
        fun createRoute(userId: Int) = "public_profile/$userId"
    }
}