package com.goldensales.app.data

import android.content.Context
import com.goldensales.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-wide singletons: the session, the HTTP client and the four backend APIs.
 * Provided by Hilt; see [com.goldensales.app.di.ApiModule] for the individual APIs.
 */
@Singleton
class AppContainer @Inject constructor(@ApplicationContext context: Context) {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val sessionStore = SessionStore(context)

    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Emits when a request comes back 401, so the UI can return to sign-in. */
    val sessionExpired: SharedFlow<Unit> = _sessionExpired

    private val authInterceptor = Interceptor { chain ->
        val token = sessionStore.session.value?.token
        val request = if (token != null) {
            chain.request().newBuilder().header("Authorization", "Bearer $token").build()
        } else {
            chain.request()
        }
        val response = chain.proceed(request)
        val isLogin = request.url.encodedPath.endsWith("/api/auth/login")
        if (response.code == 401 && token != null && !isLogin) {
            appScope.launch {
                sessionStore.clear()
                _sessionExpired.tryEmit(Unit)
            }
        }
        response
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(authInterceptor)
        .build()

    private val converterFactory = AppJson.asConverterFactory("application/json".toMediaType())

    private fun retrofit(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(httpClient)
        .addConverterFactory(converterFactory)
        .build()

    val authApi: AuthApi = retrofit(BuildConfig.AUTH_URL).create(AuthApi::class.java)
    val productApi: ProductApi = retrofit(BuildConfig.PRODUCT_URL).create(ProductApi::class.java)
    val customerApi: CustomerApi = retrofit(BuildConfig.CUSTOMER_URL).create(CustomerApi::class.java)
    val salesApi: SalesApi = retrofit(BuildConfig.SALES_URL).create(SalesApi::class.java)

    suspend fun signIn(email: String, password: String): Result<UserDto> =
        apiCall { authApi.login(LoginRequest(email, password)) }
            .mapCatching { auth ->
                sessionStore.save(auth)
                auth.user
            }

    val currentUser: UserDto? get() = sessionStore.session.value?.user
    val isAdmin: Boolean get() = currentUser?.isAdmin == true

    suspend fun signOut() {
        sessionStore.clear()
    }
}
