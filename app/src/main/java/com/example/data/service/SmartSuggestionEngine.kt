package com.example.data.service

import com.example.data.local.LearnedWordEntity
import com.example.data.model.SmartSuggestion
import com.example.data.model.SuggestionKind

/**
 * Offline suggestion engine powered strictly by the user's own saved words,
 * places, and tags (plus light Bangla/English/Banglish typing helpers).
 */
object SmartSuggestionEngine {

    fun getSuggestions(
        currentText: String,
        learnedWords: List<LearnedWordEntity>,
        savedPlaces: List<String>,
        savedTags: List<String>
    ): List<SmartSuggestion> {
        val trimmed = currentText.trimEnd()
        val lastToken = trimmed.split(Regex("\\s+"))
            .lastOrNull()
            .orEmpty()
            .trim(',', '.', '!', '?', ';', ':')
            .lowercase()

        val results = mutableListOf<SmartSuggestion>()

        // 1. User's frequency-ranked learned words matching typed prefix
        if (lastToken.isNotEmpty()) {
            learnedWords
                .filter { it.word.lowercase().startsWith(lastToken) && it.word.lowercase() != lastToken }
                .take(5)
                .forEach { entity ->
                    results.add(
                        SmartSuggestion(
                            id = "word_${entity.word}",
                            displayText = entity.word,
                            insertText = entity.word,
                            kind = SuggestionKind.LEARNED_WORD,
                            isFullReplacement = true
                        )
                    )
                }
        }

        // 2. User's own saved tags when typing "#"
        if (lastToken.startsWith("#")) {
            savedTags
                .filter { it.lowercase().startsWith(lastToken) && it.lowercase() != lastToken }
                .take(4)
                .forEach { tag ->
                    results.add(
                        SmartSuggestion(
                            id = "tag_$tag",
                            displayText = tag,
                            insertText = "",
                            kind = SuggestionKind.TAG,
                            triggerTag = tag
                        )
                    )
                }
        }

        // 3. User's own saved places
        if (lastToken.length >= 2) {
            savedPlaces
                .filter { it.lowercase().contains(lastToken) }
                .distinct()
                .take(3)
                .forEach { place ->
                    results.add(
                        SmartSuggestion(
                            id = "place_$place",
                            displayText = place,
                            insertText = place,
                            kind = SuggestionKind.LOCATION
                        )
                    )
                }
        }

        return results.distinctBy { it.id }.take(8)
    }

    fun extractWordsForLearning(text: String): List<String> {
        return text
            .split(Regex("[\\s,.;:!?()\\[\\]\"'—–]+"))
            .map { it.trim() }
            .filter { word ->
                word.length in 3..24 &&
                    !word.startsWith("http") &&
                    !word.startsWith("#") &&
                    word.any { ch -> ch.isLetter() || ch in '\u0980'..'\u09FF' }
            }
            .map { it.lowercase() }
    }
}
