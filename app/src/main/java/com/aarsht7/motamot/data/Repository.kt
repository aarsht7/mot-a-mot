package com.aarsht7.motamot.data

import android.content.Context
import android.util.AtomicFile
import com.aarsht7.motamot.BuildConfig
import com.aarsht7.motamot.model.Deck
import com.aarsht7.motamot.model.LearningData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI

val codec = Json { ignoreUnknownKeys = true; encodeDefaults = true }
const val REPOSITORY_URL = "https://github.com/aarsht7/mot-a-mot"
const val DECK_URL = "https://raw.githubusercontent.com/aarsht7/mot-a-mot/main/content/deck.json"

fun InputStream.readLimited(limit: Int = 2 * 1024 * 1024): String {
    val bytes = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        require(bytes.size() + count <= limit) { "File is too large" }
        bytes.write(buffer, 0, count)
    }
    return bytes.toString(Charsets.UTF_8.name())
}

data class Loaded(val deck: Deck, val data: LearningData, val notice: String? = null)
data class AppRelease(val version: String, val url: String, val sourceCommit: String? = null)

internal fun releaseEndpoint(development: Boolean): String =
    "https://api.github.com/repos/aarsht7/mot-a-mot/releases/" + if (development) "tags/dev-latest" else "latest"

internal fun parseAppRelease(response: String, development: Boolean): AppRelease? {
    val release = codec.parseToJsonElement(response).jsonObject
    val tag = release["tag_name"]?.jsonPrimitive?.content ?: return null
    if (release["draft"]?.jsonPrimitive?.content == "true") return null
    if (development) {
        if (tag != "dev-latest") return null
    } else if (!Regex("v\\d+\\.\\d+\\.\\d+").matches(tag) || release["prerelease"]?.jsonPrimitive?.content == "true") return null
    val expectedName = if (development) "mot-a-mot-dev.apk" else "mot-a-mot.apk"
    if (release["assets"]?.jsonArray?.none { it.jsonObject["name"]?.jsonPrimitive?.content == expectedName } != false) return null
    val commit = Regex("(?m)^Source commit: ([a-f0-9]{40})\\s*$")
        .find(release["body"]?.jsonPrimitive?.content.orEmpty())?.groupValues?.get(1)
    val path = if (development) "tag/dev-latest" else "tag/$tag"
    return AppRelease(if (development) "development" else tag.removePrefix("v"), "$REPOSITORY_URL/releases/$path", commit)
}

class Repository(private val context: Context) {
    // Widget receivers/workers and the activity use the same process and transaction lock.
    // Every mutation reads the latest file; an old activity snapshot can never erase a widget review.
    companion object {
        private val lock = Mutex()
        private val updates = MutableStateFlow<LearningData?>(null)
    }
    val changes = updates.asStateFlow()
    private val progress = AtomicFile(File(context.filesDir, "learning-v1.json"))
    private val deckCache = AtomicFile(File(context.filesDir, "deck-v1.json"))

    suspend fun loadDeck(): Deck = withContext(Dispatchers.IO) {
        lock.withLock {
            val bundled = context.assets.open("deck.json").use { codec.decodeFromString<Deck>(it.readLimited()).validated() }
            val cached = runCatching { deckCache.openRead().use { codec.decodeFromString<Deck>(it.readLimited()).validated() } }.getOrNull()
            cached?.takeIf { it.version >= bundled.version } ?: bundled
        }
    }

    suspend fun load(): Loaded = withContext(Dispatchers.IO) {
        val deck = loadDeck()
        lock.withLock {
            val (data, notice) = readProgress()
            updates.value = data
            Loaded(deck, data, notice)
        }
    }

    private fun readProgress(): Pair<LearningData, String?> {
        if (!progress.baseFile.exists() && !File(progress.baseFile.path + ".bak").exists()) return LearningData() to null
        val data = runCatching { progress.openRead().use { codec.decodeFromString<LearningData>(it.readLimited(8 * 1024 * 1024)).validated() } }
        if (data.isFailure) {
            // Preserve a corrupt file for recovery rather than silently overwriting it.
            val recovered = File(context.filesDir, "learning-unreadable-${System.currentTimeMillis()}.json")
            runCatching { progress.openRead().use { input -> recovered.outputStream().use { input.copyTo(it) } } }
        }
        return data.getOrDefault(LearningData()) to if (data.isFailure) "Progress could not be read. A recovery copy was kept on this device." else null
    }

    suspend fun updateProgress(acknowledged: (LearningData, LearningData) -> Unit = { _, _ -> },
                               transform: (LearningData) -> LearningData): Pair<LearningData, LearningData> = withContext(Dispatchers.IO) {
        lock.withLock {
            val before = readProgress().first
            val after = transform(before).validated()
            if (after != before) writeAtomic(progress, codec.encodeToString(after))
            acknowledged(before, after)
            updates.value = after
            before to after
        }
    }

    suspend fun updateDeck(current: Deck): Deck? = withContext(Dispatchers.IO) {
        val raw = download(DECK_URL)
        val updated = codec.decodeFromString<Deck>(raw).validated()
        if (updated.version <= current.version) return@withContext null
        lock.withLock { writeAtomic(deckCache, raw) }
        updated
    }

    suspend fun latestRelease(): AppRelease? = withContext(Dispatchers.IO) {
        val response = download(releaseEndpoint(BuildConfig.DEBUG), allowMissing = true)
            ?: return@withContext null
        parseAppRelease(response, BuildConfig.DEBUG)
    }

    private fun download(url: String): String = requireNotNull(download(url, false))

    private fun download(url: String, allowMissing: Boolean): String? {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 12_000
        connection.readTimeout = 12_000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "MotAMot-Android/0.1")
        connection.setRequestProperty("Accept", "application/json")
        try {
            if (allowMissing && connection.responseCode == 404) return null
            check(connection.responseCode == 200) { "Server returned ${connection.responseCode}" }
            return connection.inputStream.use { it.readLimited() }
        } finally { connection.disconnect() }
    }

    private fun writeAtomic(target: AtomicFile, text: String) {
        val stream = target.startWrite()
        try { stream.write(text.toByteArray(Charsets.UTF_8)); target.finishWrite(stream) }
        catch (error: Exception) { target.failWrite(stream); throw error }
    }
}
