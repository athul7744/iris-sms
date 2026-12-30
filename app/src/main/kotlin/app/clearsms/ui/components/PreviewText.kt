package app.clearsms.ui.components

private val WHITESPACE = Regex("\\s+")

/** Longer than any preview shows, so a huge message costs a row nothing. */
private const val PREVIEW_LENGTH = 400

/** A message as a list preview: its line breaks become spaces, so the preview runs past "Dear Customer,". */
fun previewText(body: String): String = body.take(PREVIEW_LENGTH).trim().replace(WHITESPACE, " ")
