package com.example.imebrowser

import android.content.Context
import java.io.BufferedReader

/**
 * A small, offline pinyin candidate engine.
 *
 * The generated tables contain frequency-ordered single characters and words.
 * It intentionally stays simple: exact-word matches, prefix predictions,
 * single-syllable candidates and two-syllable combinations. No network calls,
 * no cloud IME SDK and no user data leave the device.
 */
class PinyinEngine(private val context: Context) {

    private val charTable = LinkedHashMap<String, List<String>>()
    private val wordTable = LinkedHashMap<String, List<String>>()
    /** Word keys in global frequency order, used for prefix suggestions. */
    private val wordKeys = ArrayList<String>(8192)
    private var loaded = false
    private var loadFailed = false

    fun load() {
        if (loaded || loadFailed) return
        try {
            readTable("pinyin_chars.tsv", charTable)
            readTable("pinyin_words.tsv", wordTable)
            wordKeys.addAll(wordTable.keys)
            loaded = true
        } catch (_: Throwable) {
            loadFailed = true
        }
    }

    private fun readTable(assetName: String, target: LinkedHashMap<String, List<String>>) {
        context.assets.open(assetName).bufferedReader().use { reader: BufferedReader ->
            reader.forEachLine { line ->
                if (line.isBlank()) return@forEachLine
                val tab = line.indexOf('\t')
                if (tab <= 0) return@forEachLine
                val key = line.substring(0, tab)
                val values = line.substring(tab + 1)
                    .split(' ')
                    .filter { it.isNotEmpty() }
                if (key.isNotEmpty() && values.isNotEmpty()) {
                    target[key] = values
                }
            }
        }
    }

    /**
     * Returns up to [limit] candidates for a raw pinyin buffer.
     * Candidate strings are committed verbatim.
     */
    fun candidates(buffer: String, limit: Int = 16): List<String> {
        if (buffer.isEmpty()) return emptyList()
        load()
        if (!loaded) return listOf(buffer)

        val out = LinkedHashSet<String>(limit * 2)
        val exactWords = wordTable[buffer]
        if (exactWords != null) {
            out.addAll(exactWords.take(limit))
        }

        val exactChars = charTable[buffer]
        if (exactChars != null) {
            out.addAll(exactChars.take(limit))
        }

        if (out.size < limit && buffer.length >= 2) {
            // Prefix prediction, e.g. "nih" -> 你好, "zhongg" -> 中国.
            for (key in wordKeys) {
                if (key.length > buffer.length && key.startsWith(buffer)) {
                    out.addAll(wordTable[key].orEmpty())
                    if (out.size >= limit) break
                }
            }
        }

        if (out.size < limit && buffer.length in 2..16) {
            // Two-syllable fallback for inputs without a stored word.
            for (split in 1 until buffer.length) {
                val left = charTable[buffer.substring(0, split)]
                val right = charTable[buffer.substring(split)]
                if (left.isNullOrEmpty() || right.isNullOrEmpty()) continue
                for (first in left.take(4)) {
                    for (second in right.take(4)) {
                        out.add(first + second)
                        if (out.size >= limit) break
                    }
                    if (out.size >= limit) break
                }
                if (out.size >= limit) break
            }
        }

        if (out.isEmpty()) {
            // Let the user commit the raw pinyin instead of trapping input.
            out.add(buffer)
        }
        return out.take(limit)
    }
}
