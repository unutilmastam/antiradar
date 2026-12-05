package uz.itcode.ogoh

import android.os.Build
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import okhttp3.HttpUrl.Companion.toHttpUrl
import uz.itcode.ogoh.core.network.ApiConfig

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun apiConfig(): ApiConfig = ApiConfig(
        baseUrl = BuildConfig.API_BASE_URL.toHttpUrl(),
        appVersion = BuildConfig.VERSION_NAME,
        osVersion = Build.VERSION.SDK_INT,
        model = Build.MODEL.orEmpty(),
    )
}
