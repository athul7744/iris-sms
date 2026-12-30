package app.clearsms.data.db

/** The SQL side of [app.clearsms.domain.model.InboxPill.shows], for a messages row named `m`. */
object InboxPillSql {
    /** A phone number: no letters and at least seven digits. */
    const val FROM_PHONE =
        "(m.sender NOT GLOB '*[A-Za-z]*' AND m.sender GLOB '*[0-9]*[0-9]*[0-9]*[0-9]*[0-9]*[0-9]*[0-9]*')"

    /** True for every row when `:pill` is null. */
    const val SHOWS =
        """(:pill IS NULL OR m.category = :pill
            OR (:pill = 'PERSONAL' AND m.category = 'UNKNOWN' AND $FROM_PHONE)
            OR (:pill = 'TRANSACTIONAL'
                AND (m.category IN ('IMPORTANT', 'OTP') OR (m.category = 'UNKNOWN' AND NOT $FROM_PHONE))))"""
}
