package app.clearsms.ui.components

import app.clearsms.domain.categorizer.SenderIdLookup
import app.clearsms.sms.ContactsSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The name the inbox shows for a sender. */
fun interface SenderNames {
    fun nameOf(sender: String): String
}

@Module
@InstallIn(SingletonComponent::class)
object SenderNamesModule {
    @Provides
    fun provideSenderNames(
        contacts: ContactsSource,
        directory: SenderIdLookup,
    ): SenderNames = SenderNames { resolveSenderDisplay(it, contacts::lookup) { id -> directory.lookup(id)?.name }.name }
}
