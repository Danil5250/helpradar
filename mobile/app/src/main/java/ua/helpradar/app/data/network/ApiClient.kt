package ua.helpradar.app.data.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import ua.helpradar.app.data.network.api.*

object ApiClient {
    const val BASE_URL = "https://helpradar-abbbbf5bc2d0.herokuapp.com/"

    private val cookieStore = mutableMapOf<String, List<Cookie>>()

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            cookieStore[url.host] = cookies
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            return cookieStore[url.host] ?: emptyList()
        }
    }

    fun clearCookies() {
        cookieStore.clear()
    }

    private val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Origin", "https://helpradar-nure.vercel.app")
                .build()
            chain.proceed(request)
        }
        .addInterceptor(logging)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .addConverterFactory(GsonConverterFactory.create())
        .client(okHttpClient)
        .build()

    val authService: AuthApiService by lazy {
        retrofit.create(AuthApiService::class.java)
    }

    val announcementApiService: AnnouncementApiService by lazy {
        retrofit.create(AnnouncementApiService::class.java)
    }

    val geocodingService: GeocodingApiService by lazy {
        retrofit.create(GeocodingApiService::class.java)
    }

    val profileService: ProfileApiService by lazy {
        retrofit.create(ProfileApiService::class.java)
    }

    val helpService: HelpApiService by lazy {
        retrofit.create(HelpApiService::class.java)
    }

    val chatService: ChatApiService by lazy {
        retrofit.create(ChatApiService::class.java)
    }

    val complaintService: ComplaintApiService by lazy {
        retrofit.create(ComplaintApiService::class.java)
    }

    val gatheringService: GatheringApiService by lazy {
        retrofit.create(GatheringApiService::class.java)
    }
}