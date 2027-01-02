package app.clearsms.release

import android.content.Context

/** What changed in each release, from the notes the GitHub release carries. */
object ReleaseNotes {
    /** Every release by its version code, newest first. A new one goes on top. */
    val VERSIONS: List<Pair<Int, String>> =
        listOf(
            5 to "1.4.0",
            4 to "1.3.0",
            3 to "1.2.0",
            2 to "1.1.0",
            1 to "1.0.0",
        )

    /** Each version's name and its notes, newest first. */
    fun all(context: Context): List<Pair<String, String>> =
        VERSIONS.map { (code, name) ->
            val text =
                context.assets
                    .open("changelogs/$code.txt")
                    .bufferedReader()
                    .use { it.readText() }
            name to text.replace("\r", "").trim().replace(Regex("(?m)^- "), "\u2022 ")
        }
}
