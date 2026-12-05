package uz.itcode.ogoh.core.network

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import okhttp3.OkHttpClient

/** [ApiConfig] is provided by :app. */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    private const val CONNECT_TIMEOUT_S = 15L
    private const val READ_TIMEOUT_S = 60L

    @Provides
    @Singleton
    fun okHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
        // A full snapshot on 3G takes up to ~10 s (11-quality §4); leave room for slow links.
        .readTimeout(READ_TIMEOUT_S, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun credentials(@ApplicationContext context: Context): CredentialStore = KeystoreCredentialStore(context)

    @Provides
    @Singleton
    fun serverClock(): ServerClock = ServerClock()

    @Provides
    @Singleton
    fun api(client: OkHttpClient, config: ApiConfig, credentials: CredentialStore, clock: ServerClock): OgohApi =
        OgohApi(client, config, credentials, clock)
}
