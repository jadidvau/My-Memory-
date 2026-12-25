package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

@Database(
    entities = [
        NotebookEntity::class,
        MemoryEntryEntity::class,
        MediaBlockEntity::class,
        LearnedWordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PerfectMemoryDatabase : RoomDatabase() {
    abstract fun notebookDao(): NotebookDao
    abstract fun memoryDao(): MemoryDao
    abstract fun mediaBlockDao(): MediaBlockDao
    abstract fun learnedWordDao(): LearnedWordDao

    companion object {
        @Volatile
        private var INSTANCE: PerfectMemoryDatabase? = null

        fun getInstance(context: Context): PerfectMemoryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): PerfectMemoryDatabase {
            return Room.databaseBuilder(
                context,
                PerfectMemoryDatabase::class.java,
                "perfect_memory.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialData(getInstance(context))
                        }
                    }
                })
                .build()
        }

        suspend fun seedInitialData(db: PerfectMemoryDatabase) {
            if (db.notebookDao().count() > 0) return

            val now = System.currentTimeMillis()
            val dayMs = 24L * 60L * 60L * 1000L

            // Create a date matching today's month/day from 1 year ago for "On This Day"
            val lastYearCal = Calendar.getInstance().apply {
                add(Calendar.YEAR, -1)
            }
            val oneYearAgoToday = lastYearCal.timeInMillis

            val notebooks = listOf(
                NotebookEntity(
                    id = "nb_university",
                    title = "University Life",
                    subtitle = "ক্যাম্পাস, আড্ডা ও সোনালী বিকেল",
                    coverHex = "#1A2E4C",
                    iconName = "SCHOOL",
                    createdAt = now - 380 * dayMs,
                    sortOrder = 0
                ),
                NotebookEntity(
                    id = "nb_tours",
                    title = "Tours & Trips",
                    subtitle = "Mountains, coasts & wanderlust logs",
                    coverHex = "#1C4034",
                    iconName = "EXPLORE",
                    createdAt = now - 250 * dayMs,
                    sortOrder = 1
                )
            )
            db.notebookDao().upsertAll(notebooks)

            val entries = listOf(
                MemoryEntryEntity(
                    id = "mem_campus_golden_hour",
                    notebookId = "nb_university",
                    title = "Golden Hour at Curzon Hall",
                    createdAt = oneYearAgoToday,
                    updatedAt = oneYearAgoToday,
                    moodId = "nostalgic",
                    weatherLabel = "☀️ Golden Hour",
                    tagsCsv = "#Campus,#Friends,#Adda,#GoldenHour",
                    isFavorite = true,
                    locationName = "Curzon Hall, Dhaka University",
                    latitude = 23.7269,
                    longitude = 90.4027,
                    paperStyle = "DOTTED"
                ),
                MemoryEntryEntity(
                    id = "mem_rainy_tea",
                    notebookId = "nb_university",
                    title = "বৃষ্টির বিকেলে চায়ের আড্ডা",
                    createdAt = now - 14 * dayMs,
                    updatedAt = now - 14 * dayMs,
                    moodId = "rainy",
                    weatherLabel = "🌧️ Monsoon Rain",
                    tagsCsv = "#Campus,#Bristi,#Hangout,#Cha",
                    isFavorite = true,
                    locationName = "TSC Courtyard, Dhaka",
                    latitude = 23.7327,
                    longitude = 90.3958,
                    paperStyle = "RULED"
                ),
                MemoryEntryEntity(
                    id = "mem_sajek_clouds",
                    notebookId = "nb_tours",
                    title = "সাজেকের মেঘে ভোর",
                    createdAt = now - 45 * dayMs,
                    updatedAt = now - 45 * dayMs,
                    moodId = "adventurous",
                    weatherLabel = "🌫️ Misty Hills",
                    tagsCsv = "#Tour,#Sajek,#Friends,#Sunrise",
                    isFavorite = true,
                    locationName = "Konglak Para, Sajek Valley",
                    latitude = 23.3820,
                    longitude = 92.2938,
                    paperStyle = "DOTTED"
                ),
                MemoryEntryEntity(
                    id = "mem_coxs_bazar",
                    notebookId = "nb_tours",
                    title = "Last Sunset at Marine Drive",
                    createdAt = now - 92 * dayMs,
                    updatedAt = now - 92 * dayMs,
                    moodId = "calm",
                    weatherLabel = "☀️ Golden Hour",
                    tagsCsv = "#Tour,#Beach,#Sunset,#CoxsBazar",
                    isFavorite = false,
                    locationName = "Inani Beach, Cox's Bazar",
                    latitude = 21.2244,
                    longitude = 92.0471,
                    paperStyle = "RULED"
                )
            )
            db.memoryDao().upsertAll(entries)

            val blocks = listOf(
                // Entry 1: Curzon Hall
                MediaBlockEntity(
                    id = "blk_1_photo",
                    entryId = "mem_campus_golden_hour",
                    type = "PHOTO",
                    content = "drawable:img_campus_courtyard",
                    caption = "Red brick arches glowing before evening class.",
                    isPolaroid = true,
                    durationMs = 0L,
                    waveformData = "",
                    sortOrder = 0
                ),
                MediaBlockEntity(
                    id = "blk_1_text",
                    entryId = "mem_campus_golden_hour",
                    type = "TEXT",
                    content = "Ajke lab shesh kore sob bondhura mile Curzon Hall er bencher pase boslam. লাল ইটের দেওয়ালে বিকেলের রোদ পড়েছিল একদম সিনেমার মতো! We talked about thesis deadlines, future plans, and laughed until the campus lanterns flickered on.",
                    caption = "",
                    isPolaroid = false,
                    durationMs = 0L,
                    waveformData = "",
                    sortOrder = 1
                ),

                // Entry 2: Rainy tea
                MediaBlockEntity(
                    id = "blk_2_photo",
                    entryId = "mem_rainy_tea",
                    type = "PHOTO",
                    content = "drawable:img_campus_rain_tea",
                    caption = "মসলা চা আর বৃষ্টির শব্দ।",
                    isPolaroid = true,
                    durationMs = 0L,
                    waveformData = "",
                    sortOrder = 0
                ),
                MediaBlockEntity(
                    id = "blk_2_text",
                    entryId = "mem_rainy_tea",
                    type = "TEXT",
                    content = "হঠাৎ ঝমঝমিয়ে বৃষ্টি নামলো। জানালার পাশে বসে এক কাপ গরম চা, খোলা ডায়েরি আর পুরনো দিনের গান। Sometimes the quietest campus afternoons become the loudest memories years later.",
                    caption = "",
                    isPolaroid = false,
                    durationMs = 0L,
                    waveformData = "",
                    sortOrder = 1
                ),

                // Entry 3: Sajek Sunrise
                MediaBlockEntity(
                    id = "blk_3_photo",
                    entryId = "mem_sajek_clouds",
                    type = "PHOTO",
                    content = "drawable:img_sajek_sunrise",
                    caption = "5:42 AM — standing above a sea of clouds.",
                    isPolaroid = true,
                    durationMs = 0L,
                    waveformData = "",
                    sortOrder = 0
                ),
                MediaBlockEntity(
                    id = "blk_3_text",
                    entryId = "mem_sajek_clouds",
                    type = "TEXT",
                    content = "ভোর পাঁচটায় ঘুম থেকে উঠে কংলাক পাহাড়ের চূড়ায় পৌঁছলাম। পুরো উপত্যকা তখন সাদা মেঘের সমুদ্র! Amar jiboner shera sunrise chilo eta. No network, only cold wind, laughter, and steaming khichuri after.",
                    caption = "",
                    isPolaroid = false,
                    durationMs = 0L,
                    waveformData = "",
                    sortOrder = 1
                ),

                // Entry 4: Cox's Bazar
                MediaBlockEntity(
                    id = "blk_4_photo",
                    entryId = "mem_coxs_bazar",
                    type = "PHOTO",
                    content = "drawable:img_coxs_bazar_sunset",
                    caption = "Fishing boats resting along the amber tide.",
                    isPolaroid = true,
                    durationMs = 0L,
                    waveformData = "",
                    sortOrder = 0
                ),
                MediaBlockEntity(
                    id = "blk_4_text",
                    entryId = "mem_coxs_bazar",
                    type = "TEXT",
                    content = "Marine Drive er rasta dhore bike niye chole ashlam Inani Beach-e. সূর্য ডোবার সময় আকাশটা ছিল গভীর নীল আর সোনালী রঙের। We promised to return here together after graduation.",
                    caption = "",
                    isPolaroid = false,
                    durationMs = 0L,
                    waveformData = "",
                    sortOrder = 1
                )
            )
            db.mediaBlockDao().upsertAll(blocks)

            val starterWords = listOf(
                "bondhu" to 8, "campus" to 10, "tour" to 9, "adda" to 7, "cha" to 6,
                "সাজেক" to 5, "বৃষ্টি" to 7, "ক্যাম্পাস" to 8, "ভ্রমণ" to 6, "আড্ডা" to 7,
                "sunrise" to 5, "sunset" to 6, "memories" to 8, "friends" to 9, "bristi" to 6,
                "ajke" to 7, "graduation" to 4, "golden" to 5
            ).map { (word, freq) ->
                LearnedWordEntity(word = word, frequency = freq, lastUsedAt = now)
            }
            db.learnedWordDao().upsertAll(starterWords)
        }
    }
}
