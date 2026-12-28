package com.petitmatin.app.util

import android.content.Context
import android.graphics.Paint
import com.petitmatin.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale

data class EmojiSearchEntry(
    val emoji: String,
    val name: String,
    val normalizedName: String,
    val normalizedKeywords: List<String>,
    val normalizedAll: String,
)

/**
 * Moteur de recherche d'emojis en français basé sur l'index officiel Unicode CLDR
 * correspondant aux emojis du sélecteur Android officiel.
 */
object EmojiSearchIndex {
    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val separatorRegex = Regex("[^a-z0-9]+")

    fun normalizeForSearch(text: String): String {
        if (text.isBlank()) return ""
        val expanded = text
            .lowercase(Locale.ROOT)
            .replace("œ", "oe")
            .replace("æ", "ae")
        val decomposed = Normalizer.normalize(expanded, Normalizer.Form.NFD)
        val withoutAccents = combiningMarksRegex.replace(decomposed, "")
        return separatorRegex.replace(withoutAccents, " ").trim()
    }

    fun parseTsv(lines: Sequence<String>): List<EmojiSearchEntry> {
        val entries = ArrayList<EmojiSearchEntry>(1800)
        for (rawLine in lines) {
            if (rawLine.isBlank()) continue
            val parts = rawLine.split('\t')
            val emoji = parts.getOrNull(0)?.trim().orEmpty()
            if (emoji.isEmpty()) continue
            val name = parts.getOrNull(1)?.trim().orEmpty()
            val keywordsRaw = parts.getOrNull(2).orEmpty()

            val normalizedName = normalizeForSearch(name)
            val normalizedKeywords = keywordsRaw
                .split('|')
                .map { normalizeForSearch(it) }
                .filter { it.isNotEmpty() }

            val allText = buildString {
                if (normalizedName.isNotEmpty()) append(normalizedName)
                for (kw in normalizedKeywords) {
                    if (isNotEmpty()) append(' ')
                    append(kw)
                }
            }
            if (allText.isNotEmpty()) {
                entries.add(
                    EmojiSearchEntry(
                        emoji = emoji,
                        name = name,
                        normalizedName = normalizedName,
                        normalizedKeywords = normalizedKeywords,
                        normalizedAll = allText,
                    ),
                )
            }
        }
        return entries
    }

    fun search(
        entries: List<EmojiSearchEntry>,
        query: String,
        limit: Int = 84,
    ): List<EmojiSearchEntry> {
        val normalizedQuery = normalizeForSearch(query)
        if (normalizedQuery.isEmpty()) return emptyList()
        val terms = normalizedQuery.split(' ').filter { it.isNotEmpty() }
        if (terms.isEmpty()) return emptyList()

        val scored = ArrayList<Pair<Int, EmojiSearchEntry>>()
        for (entry in entries) {
            if (!terms.all { entry.normalizedAll.contains(it) }) continue
            val score = computeMatchScore(entry, normalizedQuery, terms)
            scored.add(score to entry)
        }

        scored.sortBy { it.first }
        return scored.take(limit).map { it.second }
    }

    /**
     * Si l'utilisateur insère directement un emoji depuis son clavier Android dans le champ
     * de recherche, on le détecte afin de le sélectionner immédiatement.
     */
    fun extractDirectEmoji(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.any { it.isLetterOrDigit() }) return null

        var hasEmojiCodePoint = false
        var i = 0
        while (i < trimmed.length) {
            val cp = trimmed.codePointAt(i)
            val charCount = Character.charCount(cp)
            val type = Character.getType(cp)
            val isEmojiLike = cp >= 0x1F000 ||
                cp in 0x2600..0x27BF ||
                cp in 0x2300..0x23FF ||
                cp in 0x2B00..0x2BFF ||
                type == Character.OTHER_SYMBOL.toInt()
            if (isEmojiLike) {
                hasEmojiCodePoint = true
                break
            }
            i += charCount
        }
        return if (hasEmojiCodePoint) trimmed else null
    }

    private fun computeMatchScore(
        entry: EmojiSearchEntry,
        fullQuery: String,
        terms: List<String>,
    ): Int {
        if (entry.normalizedName == fullQuery) return 0
        if (entry.normalizedKeywords.any { it == fullQuery }) return 1
        if (entry.normalizedName.startsWith(fullQuery)) return 2

        val nameWords = entry.normalizedName.split(' ')
        if (terms.all { term -> nameWords.any { it.startsWith(term) } }) return 3

        if (terms.all { term ->
                entry.normalizedKeywords.any { kw ->
                    kw.startsWith(term) || kw.split(' ').any { it.startsWith(term) }
                }
            }
        ) {
            return 4
        }
        return 5
    }
}

object EmojiSearchRepository {
    @Volatile
    private var cachedEntries: List<EmojiSearchEntry>? = null

    suspend fun loadEntries(context: Context): List<EmojiSearchEntry> {
        cachedEntries?.let { return it }
        return withContext(Dispatchers.IO) {
            cachedEntries?.let { return@withContext it }
            val paint = Paint()
            val parsed = context.resources
                .openRawResource(R.raw.emoji_search_fr)
                .bufferedReader(Charsets.UTF_8)
                .use { reader ->
                    EmojiSearchIndex.parseTsv(reader.lineSequence())
                }
                .filter { entry -> paint.hasGlyph(entry.emoji) }
            cachedEntries = parsed
            parsed
        }
    }
}
