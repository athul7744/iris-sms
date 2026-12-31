package app.clearsms.ui.components

private val WHITESPACE = Regex("\\s+")

/** Longer than a preview shows: every row lays out all of it to draw one or two lines. */
private const val PREVIEW_LENGTH = 160

/** A message as a list preview: its line breaks become spaces, so the preview runs past "Dear Customer,". */
fun previewText(body: String): String = body.take(PREVIEW_LENGTH).trim().replace(WHITESPACE, " ")

/** "Dear Customer," and the like: a company's first words, which say nothing. */
private val GREETING = Regex("^(?:Dear|Hi|Hello)\\b[^,:!.\\n]{0,40}[,:!]\\s*", RegexOption.IGNORE_CASE)

/** Networks send missed-call texts from the caller's own number; no person writes this. */
private val CUSTOMER_GREETING = Regex("^Dear (?:Customer|Subscriber|User)\\b[,:!]?\\s*", RegexOption.IGNORE_CASE)

/** [previewText] for the inbox: a company's message starts at what it says. A person's greeting stays. */
fun inboxPreview(
    sender: String,
    body: String,
): String {
    val text = previewText(body)
    val greeting = if (sender.none(Char::isLetter)) CUSTOMER_GREETING else GREETING
    val rest = text.replaceFirst(greeting, "")
    return if (rest == text || rest.isBlank()) text else rest.replaceFirstChar(Char::uppercaseChar)
}
