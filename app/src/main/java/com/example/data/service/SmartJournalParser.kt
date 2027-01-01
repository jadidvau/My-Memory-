package com.example.data.service

import com.example.data.model.ExpenseCategory
import java.util.Locale

enum class DetectedLanguage {
    ENGLISH,
    BANGLA,
    BANGLISH
}

data class ExtractedExpense(
    val amountBdt: Double,
    val category: ExpenseCategory,
    val note: String,
    val rawMatch: String
)

data class SmartJournalAnalysis(
    val language: DetectedLanguage = DetectedLanguage.ENGLISH,
    val wordCount: Int = 0,
    val extractedExpenses: List<ExtractedExpense> = emptyList(),
    val autoTags: List<String> = emptyList(),
    val suggestedMoodId: String = "calm",
    val energyLabel: String = "Balanced",
    val detectedPeople: List<String> = emptyList(),
    val detectedPlaces: List<String> = emptyList(),
    val pullQuote: String? = null
) {
    val hasInsights: Boolean
        get() = wordCount >= 3 && (
            extractedExpenses.isNotEmpty() ||
                autoTags.isNotEmpty() ||
                detectedPeople.isNotEmpty() ||
                detectedPlaces.isNotEmpty() ||
                !pullQuote.isNullOrBlank()
            )
}

/**
 * Fast, 100% offline on-device analyzer for Bangla (বাংলা), Banglish, and English journal notes.
 * Detects language, BDT expenses, activity tags, mood/energy, people/places, and best pull-quote.
 */
object SmartJournalParser {

    private val banglishMarkers = setOf(
        "ami", "amra", "amar", "tumi", "tomar", "amader", "ajke", "aj", "kalk", "kalke", "goto",
        "jacchi", "jachhi", "gelam", "gelo", "ashlam", "aslam", "pouchalam", "pouchaisi", "poucha",
        "korlam", "korchi", "korsi", "khailam", "khelam", "khacchi", "khoroch", "khoroc", "bhara",
        "bara", "taka", "tk", "nasta", "khabar", "bhalo", "valo", "khub", "onek", "sundor", "shundor",
        "moja", "baje", "kosto", "bristi", "brishti", "rod", "batas", "shokal", "sokal", "dupure",
        "dupur", "bikal", "shondha", "sondha", "raat", "rat", "gram", "bazar", "rasta", "bari",
        "ghum", "bondhu", "vai", "bhai", "apu", "ma", "baba", "choto", "boro", "ekta", "duita",
        "kotha", "dekha", "dekhlam", "shunlam", "laglo", "lagche", "hobe", "hoilo", "hoyeche",
        "chilo", "chilam", "thakbo", "thaklam", "shuru", "shes", "shesh", "sathe", "shathe",
        "niye", "theke", "kore", "diye", "jonno", "kintu", "abar", "ekhon", "tokhon", "pore",
        "cha", "rickshaw", "ghure", "ghurte", "ferar", "ferot", "poth", "nodir", "nodi", "pahar"
    )

    private val activityTagRules: List<Pair<List<String>, String>> = listOf(
        listOf("field visit", "fieldwork", "field work", "field", "ফিল্ড", "মাঠপর্যায়", "পরিদর্শন") to "#FieldVisit",
        listOf("village", "gram", "rural", "গ্রাম", "গ্রামে") to "#Village",
        listOf("market", "bazaar", "bazar", "হাট", "বাজার") to "#Market",
        listOf("bus", "বাসে", "বাস") to "#Bus",
        listOf("train", "ট্রেন", "ট্রেনে") to "#Train",
        listOf("jacchi", "jachhi", "pouchalam", "journey", "travel", "road", "rasta", "highway", "যাত্রা", "রাস্তা", "পৌঁছালাম", "যাচ্ছি") to "#Journey",
        listOf("breakfast", "nasta", "নাস্তা", "সকালের খাবার") to "#Breakfast",
        listOf("lunch", "dupur", "dupure", "দুপুরের খাবার") to "#Lunch",
        listOf("dinner", "raat", "রাতের খাবার") to "#Dinner",
        listOf("cha", "tea", "coffee", "চা", "কফি") to "#TeaBreak",
        listOf("presentation", "slide", "pitch", "উপস্থাপনা", "প্রেজেন্টেশন") to "#Presentation",
        listOf("group work", "team", "meeting", "discussion", "গ্রুপ ওয়ার্ক", "দলগত") to "#GroupWork",
        listOf("sports", "cricket", "football", "game", "khela", "খেলা", "স্পোর্টস") to "#Sports",
        listOf("cultural", "concert", "music", "song", "gaan", "গান", "সাংস্কৃতিক") to "#Cultural",
        listOf("gala", "farewell", "celebration", "party", "উৎসব", "বিদায়") to "#Gala",
        listOf("tour", "trip", "explore", "ghurte", "ghure", "ট্যুর", "ভ্রমণ") to "#Tour",
        listOf("rain", "bristi", "brishti", "monsoon", "বৃষ্টি", "মেঘ") to "#Rain",
        listOf("sun", "sunny", "rod", "রোদ", "রৌদ্র") to "#Sunny",
        listOf("sunset", "sunrise", "sky", "evening", "bikal", "shondha", "সূর্যাস্ত", "সন্ধ্যা", "আকাশ") to "#Sunset",
        listOf("river", "nodi", "nodir", "boat", "nouka", "নদী", "নৌকা") to "#River",
        listOf("friends", "bondhu", "adda", "বন্ধু", "আড্ডা") to "#Friends",
        listOf("reflection", "learned", "insight", "memory", "স্মৃতি", "অনুভব") to "#Reflection"
    )

    private val moodRules: List<Pair<String, List<String>>> = listOf(
        "happy" to listOf("happy", "joy", "amazing", "awesome", "fun", "laughed", "smile", "moja", "bhalo", "valo", "khushi", "sundor", "shundor", "great", "best", "enjoyed", "আনন্দ", "মজা", "দারুণ", "খুশি", "ভালো", "সুন্দর"),
        "grateful" to listOf("grateful", "thankful", "blessed", "thanks", "dhonnobad", "kind", "hospitality", "warmth", "কৃতজ্ঞ", "ধন্যবাদ", "আপ্যায়ন"),
        "inspired" to listOf("inspired", "insight", "learned", "idea", "proud", "motivat", "presentation", "achieved", "অনুপ্রাণিত", "শিখলাম", "গর্বিত", "নতুন ধারণা"),
        "adventurous" to listOf("tour", "journey", "bus", "train", "explore", "field", "market", "pouchalam", "jacchi", "river", "boat", "travel", "ভ্রমণ", "যাত্রা", "ঘুরতে", "নৌকা", "অভিযান"),
        "nostalgic" to listOf("remember", "memory", "miss", "farewell", "gala", "last day", "old", "smriti", "mon pore", "স্মৃতি", "মনে পড়ে", "বিদায়"),
        "tired" to listOf("tired", "exhausted", "sleepy", "long day", "heavy", "klanto", "ghum", "kosto", "ক্লান্ত", "ঘুম", "কষ্ট"),
        "reflective" to listOf("reflect", "think", "realize", "wonder", "quiet", "thought", "meaning", "bhabna", "chinta", "মনে হলো", "ভাবছি", "চিন্তা", "নীরব"),
        "calm" to listOf("calm", "peace", "peaceful", "sunset", "breeze", "morning", "batas", "shanti", "শান্ত", "প্রশান্ত", "বাতাস", "সকাল")
    )

    private val expenseKeywordCategories: List<Pair<List<String>, ExpenseCategory>> = listOf(
        listOf("bhara", "bara", "fare", "bus", "train", "auto", "rickshaw", "riksa", "cng", "van", "boat", "uber", "pathao", "transport", "ভাড়া", "বাস", "ট্রেন", "রিকশা", "সিএনজি", "নৌকা", "ভ্যান") to ExpenseCategory.TRANSPORT,
        listOf("nasta", "breakfast", "lunch", "dinner", "food", "khabar", "cha", "tea", "coffee", "snack", "snacks", "water", "juice", "biryani", "rice", "eat", "meal", "খাবার", "নাস্তা", "চা", "কফি", "পানি", "বিরিয়ানি", "দুপুর", "রাত") to ExpenseCategory.FOOD,
        listOf("hotel", "stay", "room", "resort", "lodge", "hostel", "rent", "হোটেল", "রুম", "থাকা") to ExpenseCategory.STAY,
        listOf("ticket", "entry", "pass", "fee", "টিকিট", "প্রবেশ") to ExpenseCategory.TICKET,
        listOf("khoroch", "khoroc", "spent", "cost", "paid", "buy", "bought", "shopping", "kinte", "kinlam", "bazar", "খরচ", "কিনলাম", "কেনা", "বাজার") to ExpenseCategory.OTHER
    )

    private val properNounStoplist = setOf(
        "i", "we", "you", "they", "he", "she", "it", "this", "that", "these", "those", "there", "here",
        "today", "yesterday", "tomorrow", "morning", "afternoon", "evening", "night", "day", "week",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "mon", "tue", "wed", "thu", "fri", "sat", "sun",
        "january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december",
        "jan", "feb", "mar", "apr", "jun", "jul", "aug", "sep", "sept", "oct", "nov", "dec",
        "the", "and", "but", "for", "with", "from", "about", "after", "before", "during", "when", "while",
        "am", "pm", "bdt", "gps", "pdf", "lfe", "au", "pbn", "ok", "yes", "no", "not", "all", "very", "also", "then", "now", "just",
        "field", "visit", "lunch", "dinner", "breakfast", "snacks", "group", "work", "presentation", "cultural", "sports", "gala", "tour"
    )

    // Currency after amount: "500 tk", "250 taka", "৳ 120", "150 bdt", "৩০০ টাকা"
    private val currencyAfterRegex = Regex(
        """(?<![\d.])(\d{1,6}(?:[.,]\d{1,2})?)\s*(?:tk\.?|taka|bdt|টাকা)(?![a-zA-Z\u0980-\u09FF])""",
        RegexOption.IGNORE_CASE
    )
    // Currency before amount: "৳120", "৳ 120", "tk 300", "bdt 500"
    private val currencyBeforeRegex = Regex(
        """(?:৳|tk\.?|taka|bdt)\s*(\d{1,6}(?:[.,]\d{1,2})?)(?![\d])""",
        RegexOption.IGNORE_CASE
    )
    // Banglish / English expense word followed by amount: "bhara 300", "khoroch 150", "ভাড়া ২০০"
    private val keywordAmountRegex = Regex(
        """(bhara|bara|khoroch|khoroc|nasta|ticket|rent|hotel|food|lunch|dinner|breakfast|cng|rickshaw|auto|bus|train|cha|tea|coffee|ভাড়া|খরচ|নাস্তা|টিকিট|রিকশা|সিএনজি|বাস|ট্রেন|হোটেল|চা)\s*[:=-]?\s*(\d{1,6}(?:[.,]\d{1,2})?)(?![\d])""",
        RegexOption.IGNORE_CASE
    )

    fun analyze(
        rawText: String,
        savedPeople: List<String> = emptyList(),
        savedPlaces: List<String> = emptyList()
    ): SmartJournalAnalysis {
        if (rawText.isBlank()) return SmartJournalAnalysis()

        val normalized = normalizeBanglaDigits(rawText)
        val lower = normalized.lowercase(Locale.ROOT)
        val tokens = lower.split(Regex("""[\s,.;:!?।()\[\]{}"'/\\]+""")).filter { it.isNotBlank() }

        val language = detectLanguage(rawText, tokens)
        val expenses = extractExpenses(normalized)
        val tags = detectActivityTags(lower)
        val (moodId, energy) = detectMoodAndEnergy(lower)
        val detectedPeople = detectSavedMatches(rawText, savedPeople)
        val detectedPlaces = detectPlaces(rawText, savedPlaces, detectedPeople)
        val pullQuote = pickBestPullQuote(rawText)

        return SmartJournalAnalysis(
            language = language,
            wordCount = tokens.size,
            extractedExpenses = expenses,
            autoTags = tags,
            suggestedMoodId = moodId,
            energyLabel = energy,
            detectedPeople = detectedPeople,
            detectedPlaces = detectedPlaces,
            pullQuote = pullQuote
        )
    }

    private fun normalizeBanglaDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '০'..'৯') sb.append(('0' + (ch - '০'))) else sb.append(ch)
        }
        return sb.toString()
    }

    private fun detectLanguage(rawText: String, lowerTokens: List<String>): DetectedLanguage {
        val banglaChars = rawText.count { it in '\u0980'..'\u09FF' }
        val latinChars = rawText.count { it in 'a'..'z' || it in 'A'..'Z' }
        if (banglaChars >= 4 && banglaChars * 3 >= latinChars) {
            return DetectedLanguage.BANGLA
        }
        if (banglaChars > 0 && latinChars == 0) {
            return DetectedLanguage.BANGLA
        }
        val banglishHits = lowerTokens.count { it in banglishMarkers }
        if (banglishHits >= 2 || (lowerTokens.size in 1..6 && banglishHits >= 1)) {
            return DetectedLanguage.BANGLISH
        }
        return DetectedLanguage.ENGLISH
    }

    private fun extractExpenses(normalized: String): List<ExtractedExpense> {
        val results = mutableListOf<ExtractedExpense>()
        val usedRanges = mutableListOf<IntRange>()

        fun overlaps(range: IntRange): Boolean = usedRanges.any { it.first <= range.last && range.first <= it.last }

        fun addMatch(range: IntRange, amountStr: String, contextKeyword: String? = null) {
            if (overlaps(range)) return
            val amount = amountStr.replace(",", "").toDoubleOrNull() ?: return
            if (amount <= 0.0 || amount > 500_000.0) return

            val winStart = (range.first - 26).coerceAtLeast(0)
            val winEnd = (range.last + 26).coerceAtMost(normalized.length)
            val contextWindow = normalized.substring(winStart, winEnd).lowercase(Locale.ROOT)
            val probe = contextKeyword?.lowercase(Locale.ROOT) ?: contextWindow

            val (category, noteLabel) = inferExpenseCategory(probe, contextWindow)
            results.add(
                ExtractedExpense(
                    amountBdt = amount,
                    category = category,
                    note = noteLabel,
                    rawMatch = normalized.substring(range.first, (range.last + 1).coerceAtMost(normalized.length)).trim()
                )
            )
            usedRanges.add(range)
        }

        currencyBeforeRegex.findAll(normalized).forEach { m ->
            addMatch(m.range, m.groupValues[1])
        }
        currencyAfterRegex.findAll(normalized).forEach { m ->
            addMatch(m.range, m.groupValues[1])
        }
        keywordAmountRegex.findAll(normalized).forEach { m ->
            addMatch(m.range, m.groupValues[2], m.groupValues[1])
        }

        return results.take(6)
    }

    private fun inferExpenseCategory(probe: String, window: String): Pair<ExpenseCategory, String> {
        for ((keywords, cat) in expenseKeywordCategories) {
            val hit = keywords.firstOrNull { kw -> probe.contains(kw) || window.contains(kw) }
            if (hit != null) {
                val label = when (cat) {
                    ExpenseCategory.TRANSPORT -> hit.replaceFirstChar { it.uppercase() }
                    ExpenseCategory.FOOD -> hit.replaceFirstChar { it.uppercase() }
                    ExpenseCategory.STAY -> hit.replaceFirstChar { it.uppercase() }
                    ExpenseCategory.TICKET -> hit.replaceFirstChar { it.uppercase() }
                    ExpenseCategory.OTHER -> hit.replaceFirstChar { it.uppercase() }
                }
                return cat to label
            }
        }
        return ExpenseCategory.OTHER to "Expense"
    }

    private fun detectActivityTags(lower: String): List<String> {
        val found = mutableListOf<String>()
        for ((keywords, tag) in activityTagRules) {
            if (keywords.any { kw -> lower.contains(kw) }) {
                if (tag !in found) found.add(tag)
            }
        }
        return found.take(6)
    }

    private fun detectMoodAndEnergy(lower: String): Pair<String, String> {
        var bestMood = "calm"
        var bestScore = 0
        for ((moodId, keywords) in moodRules) {
            val score = keywords.count { kw -> lower.contains(kw) }
            if (score > bestScore) {
                bestScore = score
                bestMood = moodId
            }
        }
        val energy = when (bestMood) {
            "happy", "adventurous", "inspired" -> "High Energy"
            "tired" -> "Quiet / Resting"
            "reflective", "nostalgic" -> "Reflective"
            else -> "Balanced"
        }
        return bestMood to energy
    }

    private fun detectSavedMatches(rawText: String, candidates: List<String>): List<String> {
        if (candidates.isEmpty()) return emptyList()
        val lower = rawText.lowercase(Locale.ROOT)
        return candidates
            .filter { it.trim().length >= 2 }
            .filter { lower.contains(it.trim().lowercase(Locale.ROOT)) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(6)
    }

    private fun detectPlaces(
        rawText: String,
        savedPlaces: List<String>,
        alreadyPeople: List<String>
    ): List<String> {
        val peopleLower = alreadyPeople.map { it.lowercase(Locale.ROOT) }.toSet()
        val found = detectSavedMatches(rawText, savedPlaces).toMutableList()
        val existingLower = found.map { it.lowercase(Locale.ROOT) }.toMutableSet()

        // Also gently spot mid-sentence capitalized proper nouns (likely place/friend names)
        val capRegex = Regex("""(?<=[a-z,]\s)([A-Z][a-z]{2,18}(?:\s+[A-Z][a-z]{2,16})?)""")
        capRegex.findAll(rawText).forEach { m ->
            val candidate = m.groupValues[1].trim()
            val cLower = candidate.lowercase(Locale.ROOT)
            val firstWordLower = cLower.substringBefore(' ')
            if (firstWordLower !in properNounStoplist &&
                cLower !in peopleLower &&
                cLower !in existingLower &&
                found.size < 5
            ) {
                found.add(candidate)
                existingLower.add(cLower)
            }
        }
        return found.take(5)
    }

    fun pickBestPullQuote(rawText: String): String? {
        val sentences = rawText
            .split(Regex("""(?<=[.!?।])\s+|\n+"""))
            .map { it.trim().trim('"', '\'', '“', '”') }
            .filter { it.length in 24..165 }
            .filter { s ->
                // Skip pure numeric/expense fragments
                val digitRatio = s.count { it.isDigit() }.toFloat() / s.length.coerceAtLeast(1)
                digitRatio < 0.25f
            }

        if (sentences.isEmpty()) return null

        val reflectiveBonus = listOf(
            "felt", "remember", "memory", "beautiful", "sunset", "morning", "grateful", "learned",
            "moment", "smile", "peace", "heart", "dream", "life", "never forget", "together",
            "sundor", "shundor", "bhalo", "valo", "moja", "smriti", "shanti", "mone", "mon",
            "সুন্দর", "স্মৃতি", "ভালো", "শান্তি", "মুহূর্ত", "মনে", "আনন্দ", "স্বপ্ন", "জীবন"
        )

        return sentences.maxByOrNull { s ->
            var score = 0
            // Sweet spot length for editorial pull-quotes: 45–115 chars
            score += when (s.length) {
                in 45..115 -> 4
                in 30..140 -> 2
                else -> 0
            }
            val low = s.lowercase(Locale.ROOT)
            score += reflectiveBonus.count { low.contains(it) } * 3
            if (s.endsWith("!") || s.endsWith("।")) score += 1
            score
        }
    }
}
