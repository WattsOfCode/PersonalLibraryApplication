package com.example.booknookv2

import android.app.Application
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class BookNookApplication : Application() {

    val database by lazy { AppDatabase.getDatabase(this) }

    /** One shared HTTP client with timeouts, used by both book services. */
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                // Open Library asks apps to identify themselves; it then allows 3 requests a second.
                chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
            }
            .build()
    }

    private fun retrofit(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(httpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val lookupService by lazy {
        BookLookupService(
            google = retrofit("https://www.googleapis.com/").create(GoogleBooksService::class.java),
            openLibrary = retrofit("https://openlibrary.org/").create(OpenLibraryService::class.java),
            cache = RoomLookupCache(database.lookupCacheDao()),
            // Empty unless GOOGLE_BOOKS_API_KEY is set in local.properties. See README.
            googleApiKey = BuildConfig.GOOGLE_BOOKS_API_KEY.ifBlank { null }
        )
    }

    val bookRepository by lazy {
        BookRepository(database.bookDao(), database.bookcaseDao(), lookupService)
    }

    val userRepository by lazy { UserRepository(database.userDao()) }

    override fun onCreate() {
        super.onCreate()
        UserSession.init(this)
    }

    companion object {
        // Replace the link with your own contact page if you publish the app.
        private val USER_AGENT =
            "BookNookV2/" + BuildConfig.VERSION_NAME + " (https://github.com/WattsOfCode/PersonalLibraryApplication)"
    }
}
