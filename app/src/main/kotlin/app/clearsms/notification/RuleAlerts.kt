package app.clearsms.notification

import app.clearsms.data.repository.MessageRepository
import app.clearsms.data.rules.RuleThen
import app.clearsms.domain.model.Category
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** What the user's rules do with a message, for [IncomingMessageRouter]. */
fun interface RuleAlerts {
    suspend fun thenFor(
        sender: String,
        body: String,
        category: Category,
    ): RuleThen?
}

@Module
@InstallIn(SingletonComponent::class)
object RuleAlertsModule {
    @Provides
    fun provideRuleAlerts(messages: MessageRepository): RuleAlerts = RuleAlerts(messages::ruleThen)
}
