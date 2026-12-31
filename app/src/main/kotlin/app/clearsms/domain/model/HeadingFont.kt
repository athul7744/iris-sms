package app.clearsms.domain.model

/** The typeface of titles, pills and buttons. Stored by NAME; add entries, never rename them. */
enum class HeadingFont(
    /** The typeface's own name, the same in every language. */
    val label: String,
) {
    BRICOLAGE_GROTESQUE("Bricolage Grotesque"),
    FRAUNCES("Fraunces"),
    HANKEN_GROTESK("Hanken Grotesk"),
    LORA("Lora"),
    ;

    companion object {
        val DEFAULT = BRICOLAGE_GROTESQUE
    }
}
