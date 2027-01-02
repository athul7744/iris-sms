package app.clearsms.work

import app.clearsms.data.repository.CardDueSettler
import app.clearsms.data.repository.DeliveryDueSettler
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Brings Due up to date after many messages changed at once: closes paid card bills and parcels that came, then sets the alarms. */
fun interface DueUpkeep {
    suspend fun refresh()
}

@Module
@InstallIn(SingletonComponent::class)
object DueUpkeepModule {
    @Provides
    fun provideDueUpkeep(
        settler: CardDueSettler,
        parcels: DeliveryDueSettler,
        alarms: ReminderAlarmScheduler,
    ): DueUpkeep =
        DueUpkeep {
            settler.settle()
            parcels.settle()
            alarms.rescheduleAll()
        }
}
