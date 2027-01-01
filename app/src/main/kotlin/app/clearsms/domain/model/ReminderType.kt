package app.clearsms.domain.model

/** Kind of payment / delivery reminder extracted from an SMS. */
enum class ReminderType {
    CREDIT_CARD,
    EMI,

    /** Recurring/fixed deposit contribution - money saved, not a loan EMI. */
    DEPOSIT,
    INSURANCE,
    SUBSCRIPTION,
    DELIVERY,

    /**
     * A dated journey (train or flight): PNR / itinerary notices surface as
     * an Alerts entry on the journey date and expire past it.
     */
    TRAVEL,
    OTHER,

    /** A date the user added from a message that is no bill: a picnic, a class. Never read from an SMS. */
    EVENT,
}
