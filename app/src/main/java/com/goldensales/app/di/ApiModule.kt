package com.goldensales.app.di

import com.goldensales.app.data.AppContainer
import com.goldensales.app.data.AuthApi
import com.goldensales.app.data.CustomerApi
import com.goldensales.app.data.ProductApi
import com.goldensales.app.data.SalesApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Exposes each backend API on its own, so ViewModels can ask for just what they use. */
@Module
@InstallIn(SingletonComponent::class)
object ApiModule {
    @Provides fun authApi(container: AppContainer): AuthApi = container.authApi
    @Provides fun productApi(container: AppContainer): ProductApi = container.productApi
    @Provides fun customerApi(container: AppContainer): CustomerApi = container.customerApi
    @Provides fun salesApi(container: AppContainer): SalesApi = container.salesApi
}
