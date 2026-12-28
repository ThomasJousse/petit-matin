package com.petitmatin.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EmojiSearchIndexTest {

    private fun loadBundledEntries(): List<EmojiSearchEntry> {
        val candidates = listOf(
            File("src/main/res/raw/emoji_search_fr.tsv"),
            File("app/src/main/res/raw/emoji_search_fr.tsv"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Fichier emoji_search_fr.tsv introuvable depuis ${File(".").absolutePath}")
        return file.useLines(Charsets.UTF_8) { EmojiSearchIndex.parseTsv(it) }
    }

    @Test
    fun bundledIndexContainsFullOfficialAndroidEmojiCatalog() {
        val entries = loadBundledEntries()
        assertTrue("Attendu > 1700 emojis officiels, trouvé ${entries.size}", entries.size > 1700)
        val uniqueEmojis = entries.map { it.emoji }.distinct()
        assertEquals("Aucun doublon attendu dans l'index", entries.size, uniqueEmojis.size)
        assertTrue(entries.all { it.name.isNotBlank() })
    }

    @Test
    fun normalizeHandlesAccentsLigaturesAndPunctuation() {
        assertEquals("cafe", EmojiSearchIndex.normalizeForSearch("Café"))
        assertEquals("coeur", EmojiSearchIndex.normalizeForSearch("Cœur"))
        assertEquals("drapeau france", EmojiSearchIndex.normalizeForSearch("Drapeau : France"))
        assertEquals("", EmojiSearchIndex.normalizeForSearch("   ---   "))
    }

    @Test
    fun searchFindsFrenchEmojisWithAndWithoutAccents() {
        val entries = loadBundledEntries()

        val cafeResults = EmojiSearchIndex.search(entries, "cafe").map { it.emoji }
        assertTrue("☕ attendu pour 'cafe'", "☕" in cafeResults)

        val cafeAccentedResults = EmojiSearchIndex.search(entries, "café").map { it.emoji }
        assertEquals(cafeResults, cafeAccentedResults)

        val coeurResults = EmojiSearchIndex.search(entries, "coeur").map { it.emoji }
        assertTrue("❤️ attendu pour 'coeur'", "❤️" in coeurResults)

        val chatResults = EmojiSearchIndex.search(entries, "chat").map { it.emoji }
        assertTrue("🐱 ou 🐈 attendu dans les premiers résultats pour 'chat'", chatResults.take(5).any { it == "🐱" || it == "🐈" })
    }

    @Test
    fun searchSupportsMultiWordQueries() {
        val entries = loadBundledEntries()
        val franceResults = EmojiSearchIndex.search(entries, "drapeau france").map { it.emoji }
        assertTrue("🇫🇷 attendu pour 'drapeau france'", "🇫🇷" in franceResults)
    }

    @Test
    fun searchHandlesEmptyAndUnknownQueriesGracefully() {
        val entries = loadBundledEntries()
        assertTrue(EmojiSearchIndex.search(entries, "").isEmpty())
        assertTrue(EmojiSearchIndex.search(entries, "   ").isEmpty())
        assertTrue(EmojiSearchIndex.search(entries, "!!!").isEmpty())
        assertTrue(EmojiSearchIndex.search(entries, "zzzzzzinexistant").isEmpty())
    }

    @Test
    fun extractDirectEmojiDetectsKeyboardEmojiAndIgnoresSearchText() {
        assertEquals("🌟", EmojiSearchIndex.extractDirectEmoji("🌟"))
        assertEquals("🇫🇷", EmojiSearchIndex.extractDirectEmoji(" 🇫🇷 "))
        assertEquals("☕", EmojiSearchIndex.extractDirectEmoji("☕"))
        assertEquals("👩‍💻", EmojiSearchIndex.extractDirectEmoji("👩‍💻"))

        assertNull(EmojiSearchIndex.extractDirectEmoji("café"))
        assertNull(EmojiSearchIndex.extractDirectEmoji("chat"))
        assertNull(EmojiSearchIndex.extractDirectEmoji("123"))
        assertNull(EmojiSearchIndex.extractDirectEmoji(""))
        assertNull(EmojiSearchIndex.extractDirectEmoji("   "))
        assertNull(EmojiSearchIndex.extractDirectEmoji("?!-"))
        assertNotNull(EmojiSearchIndex.extractDirectEmoji("☀️"))
    }
}
