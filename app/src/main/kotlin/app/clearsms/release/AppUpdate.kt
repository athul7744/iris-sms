package app.clearsms.release

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Asks GitHub for the newest release. This is the only request the app makes
 * itself. It sends the app's name and nothing about the phone, the user or
 * their messages.
 */
object AppUpdate {
    private const val LATEST = "https://api.github.com/repos/athul7744/iris-sms/releases/latest"
    private const val TIMEOUT_MS = 15_000
    private val VERSION = Regex("""v?(\d+(?:\.\d+)*)""")

    /** The newest version's number, such as "1.1.0". Throws when GitHub can't be reached or sends none. */
    fun fetchLatest(): String {
        val connection = URL(LATEST).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            // Android's own default names the phone's model.
            connection.setRequestProperty("User-Agent", "Iris-SMS")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("GitHub answered ${connection.responseCode}")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return versionIn(body) ?: throw IOException("GitHub sent no version")
        } finally {
            connection.disconnect()
        }
    }

    internal fun versionIn(json: String): String? =
        runCatching { (Json.parseToJsonElement(json).jsonObject["tag_name"] as? JsonPrimitive)?.contentOrNull }
            .getOrNull()
            ?.let(VERSION::matchEntire)
            ?.groupValues
            ?.get(1)

    fun isNewer(
        version: String,
        than: String,
    ): Boolean {
        val a = numbers(version)
        val b = numbers(than)
        for (i in 0 until maxOf(a.size, b.size)) {
            val difference = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 })
            if (difference != 0) return difference > 0
        }
        return false
    }

    private fun numbers(version: String): List<Int> = version.split(".").map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
}
