package app.clearsms.work

import app.clearsms.data.repository.CardDueSettler
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Brings Due up to date after many messages changed at once: closes paid card bills, then sets the alarms. */
fun interface DueUpkeep {
    suspend fun refresh()
}

@Module
@InstallIn(SingletonComponent::class)
object DueUpkeepModule {
    @Provides
    fun provideDueUpkeep(
        settler: CardDueSettler,
        alarms: ReminderAlarmScheduler,
    ): DueUpkeep =
        DueUpkeep {
            settler.settle()
            alarms.rescheduleAll()
        }
}
