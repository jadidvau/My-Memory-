package com.example.data.service

import com.example.data.local.LearnedWordEntity
import com.example.data.model.SmartSuggestion
import com.example.data.model.SuggestionKind

/**
 * Fast, completely offline Bangla, English, and Banglish auto-fill & smart suggestion engine.
 * Combines curated memory/tour/campus phrases, keyword-triggered templates/moods/tags,
 * user-saved places & tags, and frequency-ranked words learned from past entries.
 */
object SmartSuggestionEngine {

    private data class TriggerPack(
        val keywords: Set<String>,
        val suggestions: List<SmartSuggestion>
    )

    private val triggerPacks = listOf(
        TriggerPack(
            keywords = setOf("ajke", "aaj", "আজকে", "আজ"),
            suggestions = listOf(
                SmartSuggestion(
                    id = "trig_ajke_1",
                    displayText = "Ajke sob bondhura mile campus-e adda dilam…",
                    insertText = "Ajke sob bondhura mile campus-e adda dilam. বিকেলটা ছিল দারুণ সুন্দর!",
                    kind = SuggestionKind.TEMPLATE,
                    badge = "Template",
                    triggerTag = "#Adda",
                    triggerMoodId = "cozy"
                ),
                SmartSuggestion(
                    id = "trig_ajke_2",
                    displayText = "আজকের দিনটা সত্যিই মনে রাখার মতো…",
                    insertText = "আজকের দিনটা সত্যিই মনে রাখার মতো ছিল। ",
                    kind = SuggestionKind.PHRASE,
                    badge = "বাংলা"
                ),
                SmartSuggestion(
                    id = "trig_ajke_3",
                    displayText = "Mood: Grateful ✨",
                    insertText = "",
                    kind = SuggestionKind.MOOD,
                    badge = "Mood",
                    triggerMoodId = "joy"
                )
            )
        ),
        TriggerPack(
            keywords = setOf("today", "tonight", "morning", "evening"),
            suggestions = listOf(
                SmartSuggestion(
                    id = "trig_today_1",
                    displayText = "Today was one of those days I never want to forget…",
                    insertText = "Today was one of those days I never want to forget. Every little laugh and golden moment felt timeless.",
                    kind = SuggestionKind.TEMPLATE,
                    badge = "Template",
                    triggerMoodId = "joy"
                ),
                SmartSuggestion(
                    id = "trig_today_2",
                    displayText = "Quick highlight: best part of today was ",
                    insertText = "Best part of today was ",
                    kind = SuggestionKind.PHRASE,
                    badge = "Starter"
                ),
                SmartSuggestion(
                    id = "trig_today_3",
                    displayText = "#DailyMemory",
                    insertText = "#DailyMemory",
                    kind = SuggestionKind.TAG,
                    badge = "Tag",
                    triggerTag = "#DailyMemory"
                )
            )
        ),
        TriggerPack(
            keywords = setOf("campus", "uni", "university", "class", "lab", "ক্যাম্পাস", "ভার্সিটি"),
            suggestions = listOf(
                SmartSuggestion(
                    id = "trig_campus_1",
                    displayText = "#Campus",
                    insertText = "",
                    kind = SuggestionKind.TAG,
                    badge = "Tag",
                    triggerTag = "#Campus"
                ),
                SmartSuggestion(
                    id = "trig_campus_2",
                    displayText = "Class shesh kore canteen-e cha ar shingara…",
                    insertText = "Class shesh kore canteen-e cha ar shingara niye adda dilam!",
                    kind = SuggestionKind.TEMPLATE,
                    badge = "Banglish",
                    triggerTag = "#Friends",
                    triggerMoodId = "cozy"
                ),
                SmartSuggestion(
                    id = "trig_campus_3",
                    displayText = "ক্যাম্পাসের এই সোনালী বিকেলগুলো খুব মিস করবো।",
                    insertText = "ক্যাম্পাসের এই সোনালী বিকেলগুলো খুব মিস করবো। ",
                    kind = SuggestionKind.PHRASE,
                    badge = "বাংলা"
                )
            )
        ),
        TriggerPack(
            keywords = setOf("tour", "trip", "travel", "sajek", "cox", "sylhet", "bandarban", "ভ্রমণ", "ট্যুর"),
            suggestions = listOf(
                SmartSuggestion(
                    id = "trig_tour_1",
                    displayText = "#Tour",
                    insertText = "",
                    kind = SuggestionKind.TAG,
                    badge = "Tag",
                    triggerTag = "#Tour",
                    triggerMoodId = "adventurous"
                ),
                SmartSuggestion(
                    id = "trig_tour_2",
                    displayText = "পাহাড় আর মেঘের মাঝে হারিয়ে যাওয়ার মতো একটা সকাল…",
                    insertText = "পাহাড় আর মেঘের মাঝে হারিয়ে যাওয়ার মতো একটা সকাল। Road trip playlist on, windows down!",
                    kind = SuggestionKind.TEMPLATE,
                    badge = "Template",
                    triggerWeather = "🌫️ Misty Hills",
                    triggerTag = "#Wanderlust"
                ),
                SmartSuggestion(
                    id = "trig_tour_3",
                    displayText = "Mood: Wanderlust 🏔️",
                    insertText = "",
                    kind = SuggestionKind.MOOD,
                    badge = "Mood",
                    triggerMoodId = "adventurous"
                )
            )
        ),
        TriggerPack(
            keywords = setOf("bristi", "brishti", "rain", "rainy", "monsoon", "বৃষ্টি", "মেঘ"),
            suggestions = listOf(
                SmartSuggestion(
                    id = "trig_rain_1",
                    displayText = "Mood: Rainy 🌧️",
                    insertText = "",
                    kind = SuggestionKind.MOOD,
                    badge = "Mood",
                    triggerMoodId = "rainy",
                    triggerWeather = "🌧️ Monsoon Rain"
                ),
                SmartSuggestion(
                    id = "trig_rain_2",
                    displayText = "ঝুম বৃষ্টি আর এক কাপ গরম চা—এর চেয়ে ভালো কিছু হয় না!",
                    insertText = "ঝুম বৃষ্টি আর এক কাপ গরম চা—এর চেয়ে ভালো কিছু হয় না! ",
                    kind = SuggestionKind.PHRASE,
                    badge = "বাংলা",
                    triggerTag = "#Bristi"
                ),
                SmartSuggestion(
                    id = "trig_rain_3",
                    displayText = "Bristir din-e campus khali, ar shobai ektu nostalgia-y vese gelam.",
                    insertText = "Bristir din-e campus khali, ar shobai ektu nostalgia-y vese gelam. ",
                    kind = SuggestionKind.TEMPLATE,
                    badge = "Banglish"
                )
            )
        ),
        TriggerPack(
            keywords = setOf("bondhu", "friends", "adda", "hangout", "cha", "বন্ধু", "আড্ডা", "চা"),
            suggestions = listOf(
                SmartSuggestion(
                    id = "trig_friends_1",
                    displayText = "#Friends",
                    insertText = "",
                    kind = SuggestionKind.TAG,
                    badge = "Tag",
                    triggerTag = "#Friends"
                ),
                SmartSuggestion(
                    id = "trig_friends_2",
                    displayText = "Bondhuder sathe ei choto choto golpo-gulo shara jibon mone thakbe.",
                    insertText = "Bondhuder sathe ei choto choto golpo-gulo shara jibon mone thakbe. ",
                    kind = SuggestionKind.PHRASE,
                    badge = "Banglish",
                    triggerMoodId = "happy"
                ),
                SmartSuggestion(
                    id = "trig_friends_3",
                    displayText = "আড্ডা, হাসি আর অকারণেই কেটে যাওয়া ঘণ্টার পর ঘণ্টা।",
                    insertText = "আড্ডা, হাসি আর অকারণেই কেটে যাওয়া ঘণ্টার পর ঘণ্টা। ",
                    kind = SuggestionKind.PHRASE,
                    badge = "বাংলা"
                )
            )
        )
    )

    private val curatedPhrases = listOf(
        "Amar jiboner shera din chilo eta.",
        "সোনালী বিকেলের নরম আলো আর হাসির শব্দ।",
        "Unforgettable golden hour with the whole squad.",
        "কফি হাতে জানালার পাশে বসে পুরনো স্মৃতি।",
        "We promised to come back here together someday.",
        "মনে থাকবে এই পথচলা, এই আকাশ, এই গান।",
        "Khichuri after a rainy walk hits different!",
        "Captured on Polaroid before the sun slipped away."
    )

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

        // 1. Keyword triggers when user types trigger words
        if (lastToken.isNotEmpty()) {
            triggerPacks.forEach { pack ->
                if (pack.keywords.any { kw -> lastToken == kw || (lastToken.length >= 3 && kw.startsWith(lastToken)) }) {
                    results.addAll(pack.suggestions)
                }
            }
        }

        // 2. Frequency-ranked learned words matching current token prefix
        if (lastToken.isNotEmpty()) {
            learnedWords
                .filter { it.word.lowercase().startsWith(lastToken) && it.word.lowercase() != lastToken }
                .take(4)
                .forEach { entity ->
                    results.add(
                        SmartSuggestion(
                            id = "word_${entity.word}",
                            displayText = entity.word,
                            insertText = entity.word,
                            kind = SuggestionKind.LEARNED_WORD,
                            badge = "×${entity.frequency}",
                            isFullReplacement = true
                        )
                    )
                }
        }

        // 3. Matching saved place names
        val matchingPlaces = if (lastToken.length >= 2) {
            savedPlaces.filter { it.lowercase().contains(lastToken) }
        } else {
            savedPlaces.take(2)
        }
        matchingPlaces.distinct().take(2).forEach { place ->
            results.add(
                SmartSuggestion(
                    id = "place_$place",
                    displayText = place,
                    insertText = place,
                    kind = SuggestionKind.LOCATION,
                    badge = "Place"
                )
            )
        }

        // 4. Starter phrases / tags when input is short or no triggers matched
        if (currentText.isBlank()) {
            results.addAll(
                listOf(
                    SmartSuggestion(
                        id = "start_1",
                        displayText = "Ajke campus-e…",
                        insertText = "Ajke campus-e ",
                        kind = SuggestionKind.TEMPLATE,
                        badge = "Banglish",
                        triggerTag = "#Campus"
                    ),
                    SmartSuggestion(
                        id = "start_2",
                        displayText = "আজকের গল্প…",
                        insertText = "আজকের গল্প: ",
                        kind = SuggestionKind.PHRASE,
                        badge = "বাংলা"
                    ),
                    SmartSuggestion(
                        id = "start_3",
                        displayText = "Tour memory from…",
                        insertText = "An unforgettable tour memory from ",
                        kind = SuggestionKind.TEMPLATE,
                        badge = "Tour",
                        triggerTag = "#Tour"
                    ),
                    SmartSuggestion(
                        id = "start_4",
                        displayText = "বৃষ্টির বিকেল…",
                        insertText = "বৃষ্টির বিকেলে ",
                        kind = SuggestionKind.PHRASE,
                        badge = "বাংলা",
                        triggerMoodId = "rainy"
                    )
                )
            )
        } else if (results.size < 4) {
            curatedPhrases
                .filter { lastToken.isEmpty() || it.lowercase().contains(lastToken) }
                .take(2)
                .forEachIndexed { idx, phrase ->
                    results.add(
                        SmartSuggestion(
                            id = "curated_$idx",
                            displayText = phrase,
                            insertText = phrase,
                            kind = SuggestionKind.PHRASE,
                            badge = "Idea"
                        )
                    )
                }

            savedTags
                .filter { lastToken.startsWith("#") || results.size < 5 }
                .take(2)
                .forEach { tag ->
                    results.add(
                        SmartSuggestion(
                            id = "tag_$tag",
                            displayText = tag,
                            insertText = "",
                            kind = SuggestionKind.TAG,
                            badge = "Tag",
                            triggerTag = tag
                        )
                    )
                }
        }

        return results.distinctBy { it.id }.take(8)
    }

    /**
     * Extract meaningful words from Bangla/English/Banglish text to learn user vocabulary locally.
     */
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
