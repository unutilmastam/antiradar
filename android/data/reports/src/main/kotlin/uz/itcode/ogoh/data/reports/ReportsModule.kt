package uz.itcode.ogoh.data.reports

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import uz.itcode.ogoh.core.database.OutboxDao
import uz.itcode.ogoh.core.database.OutboxEntity
import uz.itcode.ogoh.core.network.OgohApi

@Module
@InstallIn(SingletonComponent::class)
object ReportsModule {
    @Provides
    fun scheduler(@ApplicationContext context: Context): OutboxScheduler =
        OutboxScheduler { delayMs -> OutboxWorker.schedule(context, delayMs) }

    @Provides
    fun sender(dao: OutboxDao, api: OgohApi): OutboxSender = OutboxSender(
        store = object : OutboxStore {
            override suspend fun oldest(limit: Int): List<OutboxEntity> = dao.oldest(limit)

            override suspend fun delete(clientId: String): Int = dao.delete(clientId)

            override suspend fun countAttempt(clientId: String) = dao.countAttempt(clientId)

            override suspend fun deleteOlderThan(before: Long): Int = dao.deleteOlderThan(before)
        },
        transport = OutboxTransport(api::send),
        nowMs = System::currentTimeMillis,
    )
}
