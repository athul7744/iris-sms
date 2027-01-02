package app.clearsms.domain.rules

/** Small helpers for the patterns rules are made of. */
object RulePatterns {
    private val REGEX_SPECIALS = setOf('\\', '.', '[', ']', '{', '}', '(', ')', '*', '+', '-', '?', '^', '$', '|')
    private val LEADING_INLINE_FLAGS = Regex("""^\(\?[a-zA-Z]+\)""")
    private val CATCH_ALL_EDGES = listOf(".*", ".+", "[\\s\\S]*", "[\\s\\S]+", "[\\w\\W]*", "[\\w\\W]+")

    /** [text] as a pattern that matches itself and nothing else. */
    fun escapeLiteral(text: String): String =
        buildString {
            for (c in text) {
                if (c in REGEX_SPECIALS) append('\\')
                append(c)
            }
        }

    /**
     * True when the pattern starts or ends with a catch-all wrapper such as
     * `.*` or `[\s\S]*`. The engine already scans with `find()`, so wrappers
     * add nothing but (measured) catastrophic-backtracking risk.
     */
    fun hasCatchAllWrapper(pattern: String): Boolean {
        val trimmed = pattern.trim().replace(LEADING_INLINE_FLAGS, "")
        if (CATCH_ALL_EDGES.any { trimmed.startsWith(it) }) return true
        return CATCH_ALL_EDGES.any { edge ->
            trimmed.endsWith(edge) && !trimmed.endsWith("\\" + edge)
        }
    }
}
