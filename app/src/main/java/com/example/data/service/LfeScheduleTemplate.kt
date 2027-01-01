package com.example.data.service

import com.example.data.model.FieldSession
import com.example.data.model.JourneyNode
import com.example.data.model.JourneyNodeRole
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

data class FieldLiveStatus(
    val phase: FieldPhase,
    val currentDayNumber: Int,
    val daysUntilStart: Int,
    val activeSession: FieldSession?,
    val nextSession: FieldSession?,
    val minutesUntilNext: Int?,
    val totalCompleted: Int,
    val totalSessions: Int
)

enum class FieldPhase {
    UPCOMING,
    ACTIVE,
    COMPLETED
}

object LfeScheduleTemplate {
    const val PROGRAM_CODE = "AU LFE 201 · PBN"
    const val PROGRAM_DATE_SPAN = "2–13 Jan 2027"
    const val TOTAL_DAYS = 12
    const val FIRST_DATE_ISO = "2027-01-02"
    const val LAST_DATE_ISO = "2027-01-13"

    private data class Slot(
        val start: String,
        val end: String,
        val title: String
    )

    private data class DaySpec(
        val dayNumber: Int,
        val dateIso: String,
        val dayLabel: String,
        val slots: List<Slot>
    )

    private val schedule: List<DaySpec> = listOf(
        DaySpec(
            dayNumber = 1,
            dateIso = "2027-01-02",
            dayLabel = "Sat, 2 Jan 2027",
            slots = listOf(
                Slot("9:00 AM", "4:30 PM", "On the way"),
                Slot("5:00 PM", "5:30 PM", "Snacks"),
                Slot("6:00 PM", "7:00 PM", "Room allocation"),
                Slot("7:00 PM", "8:00 PM", "Orientation"),
                Slot("8:00 PM", "9:00 PM", "Dinner")
            )
        ),
        DaySpec(
            dayNumber = 2,
            dateIso = "2027-01-03",
            dayLabel = "Sun, 3 Jan 2027",
            slots = listOf(
                Slot("8:00 AM", "9:00 AM", "Breakfast"),
                Slot("9:30 AM", "12:30 PM", "Field visit"),
                Slot("1:00 PM", "2:00 PM", "Lunch"),
                Slot("3:00 PM", "5:00 PM", "Group work"),
                Slot("5:00 PM", "5:30 PM", "Snacks"),
                Slot("6:00 PM", "7:45 PM", "Field presentation 1"),
                Slot("8:00 PM", "9:00 PM", "Dinner")
            )
        ),
        DaySpec(
            dayNumber = 3,
            dateIso = "2027-01-04",
            dayLabel = "Mon, 4 Jan 2027",
            slots = listOf(
                Slot("8:00 AM", "9:00 AM", "Breakfast"),
                Slot("9:30 AM", "12:30 PM", "Field visit"),
                Slot("1:00 PM", "2:00 PM", "Lunch"),
                Slot("3:00 PM", "5:00 PM", "Group work"),
                Slot("5:00 PM", "5:30 PM", "Snacks"),
                Slot("6:00 PM", "7:45 PM", "Field presentation 2"),
                Slot("8:00 PM", "9:00 PM", "Dinner")
            )
        ),
        DaySpec(
            dayNumber = 4,
            dateIso = "2027-01-05",
            dayLabel = "Tue, 5 Jan 2027",
            slots = listOf(
                Slot("8:00 AM", "9:00 AM", "Breakfast"),
                Slot("9:30 AM", "12:30 PM", "Field visit, final"),
                Slot("1:00 PM", "2:00 PM", "Lunch"),
                Slot("3:00 PM", "5:00 PM", "Group work"),
                Slot("5:00 PM", "5:30 PM", "Snacks"),
                Slot("6:00 PM", "7:45 PM", "Group work"),
                Slot("8:00 PM", "9:00 PM", "Dinner")
            )
        ),
        DaySpec(
            dayNumber = 5,
            dateIso = "2027-01-06",
            dayLabel = "Wed, 6 Jan 2027",
            slots = listOf(
                Slot("8:00 AM", "9:00 AM", "Breakfast"),
                Slot("10:00 AM", "11:30 AM", "Field presentation 3"),
                Slot("1:00 PM", "2:00 PM", "Lunch"),
                Slot("3:00 PM", "5:00 PM", "Cultural day, parents' day"),
                Slot("5:00 PM", "5:30 PM", "Snacks"),
                Slot("8:00 PM", "9:00 PM", "Dinner")
            )
        ),
        DaySpec(
            dayNumber = 6,
            dateIso = "2027-01-07",
            dayLabel = "Thu, 7 Jan 2027",
            slots = listOf(
                Slot("8:00 AM", "9:00 AM", "Breakfast"),
                Slot("10:00 AM", "12:30 PM", "Sports"),
                Slot("1:00 PM", "2:00 PM", "Lunch"),
                Slot("3:00 PM", "5:00 PM", "Sports"),
                Slot("5:00 PM", "5:30 PM", "Snacks"),
                Slot("6:00 PM", "7:45 PM", "Group work"),
                Slot("8:00 PM", "9:00 PM", "Dinner")
            )
        ),
        DaySpec(
            dayNumber = 7,
            dateIso = "2027-01-08",
            dayLabel = "Fri, 8 Jan 2027",
            slots = listOf(
                Slot("8:00 AM", "9:00 AM", "Breakfast"),
                Slot("9:30 AM", "12:00 PM", "Market visit"),
                Slot("1:00 PM", "2:00 PM", "Lunch"),
                Slot("3:00 PM", "5:00 PM", "Group work"),
                Slot("5:00 PM", "5:30 PM", "Snacks"),
                Slot("6:00 PM", "7:45 PM", "Field presentation 4"),
                Slot("8:00 PM", "9:00 PM", "Dinner")
            )
        ),
        DaySpec(
            dayNumber = 8,
            dateIso = "2027-01-09",
            dayLabel = "Sat, 9 Jan 2027",
            slots = listOf(
                Slot("8:00 AM", "9:00 AM", "Breakfast"),
                Slot("10:00 AM", "12:30 PM", "Group work"),
                Slot("1:00 PM", "2:00 PM", "Lunch"),
                Slot("3:00 PM", "5:00 PM", "Group work"),
                Slot("5:00 PM", "5:30 PM", "Snacks"),
                Slot("6:00 PM", "7:45 PM", "Final presentation preparation"),
                Slot("8:00 PM", "9:00 PM", "Dinner")
            )
        ),
        DaySpec(
            dayNumber = 9,
            dateIso = "2027-01-10",
            dayLabel = "Sun, 10 Jan 2027",
            slots = listOf(
                Slot("8:00 AM", "9:00 AM", "Breakfast"),
                Slot("9:30 AM", "5:00 PM", "Tour"),
                Slot("1:00 PM", "2:00 PM", "Lunch"),
                Slot("5:00 PM", "5:30 PM", "Snacks"),
                Slot("6:00 PM", "7:45 PM", "Group work"),
                Slot("8:00 PM", "9:00 PM", "Dinner")
            )
        ),
        DaySpec(
            dayNumber = 10,
            dateIso = "2027-01-11",
            dayLabel = "Mon, 11 Jan 2027",
            slots = listOf(
                Slot("8:00 AM", "9:00 AM", "Breakfast"),
                Slot("10:00 AM", "12:30 PM", "Final presentation"),
                Slot("1:00 PM", "2:00 PM", "Lunch"),
                Slot("3:00 PM", "5:00 PM", "Gala preparation"),
                Slot("5:00 PM", "5:30 PM", "Snacks"),
                Slot("6:00 PM", "7:45 PM", "Gala preparation"),
                Slot("8:00 PM", "9:00 PM", "Dinner")
            )
        ),
        DaySpec(
            dayNumber = 11,
            dateIso = "2027-01-12",
            dayLabel = "Tue, 12 Jan 2027",
            slots = listOf(
                Slot("8:00 AM", "9:00 AM", "Breakfast"),
                Slot("1:00 PM", "2:00 PM", "Lunch"),
                Slot("3:00 PM", "5:00 PM", "Gala preparation"),
                Slot("5:00 PM", "5:30 PM", "Snacks"),
                Slot("8:00 PM", "9:00 PM", "Dinner"),
                Slot("9:00 PM", "11:00 PM", "Gala")
            )
        ),
        DaySpec(
            dayNumber = 12,
            dateIso = "2027-01-13",
            dayLabel = "Wed, 13 Jan 2027",
            slots = listOf(
                Slot("8:00 AM", "9:00 AM", "Breakfast"),
                Slot("9:00 AM", "4:00 PM", "Back to Dhaka")
            )
        )
    )

    fun buildDefaultSessions(linkedJourneyId: String? = null): List<FieldSession> {
        val now = System.currentTimeMillis()
        return schedule.flatMap { day ->
            day.slots.mapIndexed { idx, slot ->
                val id = "lfe_d%02d_s%02d".format(Locale.US, day.dayNumber, idx + 1)
                FieldSession(
                    id = id,
                    programCode = PROGRAM_CODE,
                    dayNumber = day.dayNumber,
                    dateIso = day.dateIso,
                    dayLabel = day.dayLabel,
                    sortOrder = idx,
                    startTimeLabel = slot.start,
                    endTimeLabel = slot.end,
                    startMinuteOfDay = parseMinutesOfDay(slot.start),
                    endMinuteOfDay = parseMinutesOfDay(slot.end),
                    title = slot.title,
                    linkedJourneyId = linkedJourneyId,
                    updatedAt = now
                )
            }
        }
    }

    fun buildStarterJourneyNodes(journeyId: String): List<JourneyNode> {
        val highlights = listOf(
            Triple(JourneyNodeRole.START, "Day 1 • Departure to PBN", "2027-01-02" to 540),
            Triple(JourneyNodeRole.STOP, "Day 2 • Field Visit 1", "2027-01-03" to 570),
            Triple(JourneyNodeRole.STOP, "Day 3 • Field Visit 2", "2027-01-04" to 570),
            Triple(JourneyNodeRole.STOP, "Day 4 • Final Field Visit", "2027-01-05" to 570),
            Triple(JourneyNodeRole.STOP, "Day 5 • Cultural & Parents' Day", "2027-01-06" to 900),
            Triple(JourneyNodeRole.STOP, "Day 7 • Market Visit", "2027-01-08" to 570),
            Triple(JourneyNodeRole.STOP, "Day 9 • Tour Day", "2027-01-10" to 570),
            Triple(JourneyNodeRole.STOP, "Day 10 • Final Presentation", "2027-01-11" to 600),
            Triple(JourneyNodeRole.STOP, "Day 11 • Gala Night", "2027-01-12" to 1260),
            Triple(JourneyNodeRole.DESTINATION, "Day 12 • Back to Dhaka", "2027-01-13" to 540)
        )
        return highlights.mapIndexed { idx, (role, title, dateAndMin) ->
            JourneyNode(
                id = "lfe_node_%02d_%s".format(Locale.US, idx + 1, journeyId.takeLast(4)),
                journeyId = journeyId,
                role = role,
                title = title,
                placeName = if (idx == 0 || idx == highlights.lastIndex) "Dhaka" else "PBN Field Site",
                arrivedAt = sessionTimeMillis(dateAndMin.first, dateAndMin.second),
                sortOrder = idx
            )
        }
    }

    fun parseMinutesOfDay(label: String): Int {
        return try {
            val sdf = SimpleDateFormat("h:mm a", Locale.US)
            val parsed = sdf.parse(label.trim()) ?: return 0
            val cal = Calendar.getInstance().apply { time = parsed }
            cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        } catch (_: Exception) {
            0
        }
    }

    fun sessionTimeMillis(dateIso: String, minuteOfDay: Int): Long {
        val parts = dateIso.split("-").mapNotNull { it.toIntOrNull() }
        if (parts.size != 3) return System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, parts[0])
            set(Calendar.MONTH, parts[1] - 1)
            set(Calendar.DAY_OF_MONTH, parts[2])
            set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
            set(Calendar.MINUTE, minuteOfDay % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun computeLiveStatus(
        sessions: List<FieldSession>,
        nowMs: Long = System.currentTimeMillis()
    ): FieldLiveStatus {
        val source = sessions.ifEmpty { buildDefaultSessions() }
        val completedCount = source.count { it.isCompleted }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val todayIso = "%04d-%02d-%02d".format(
            Locale.US,
            nowCal.get(Calendar.YEAR),
            nowCal.get(Calendar.MONTH) + 1,
            nowCal.get(Calendar.DAY_OF_MONTH)
        )
        val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)

        val firstStartMs = sessionTimeMillis(FIRST_DATE_ISO, 0)
        val todayStartMs = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        if (todayIso < FIRST_DATE_ISO) {
            val days = TimeUnit.MILLISECONDS.toDays(firstStartMs - todayStartMs).toInt().coerceAtLeast(1)
            return FieldLiveStatus(
                phase = FieldPhase.UPCOMING,
                currentDayNumber = 1,
                daysUntilStart = days,
                activeSession = null,
                nextSession = source.firstOrNull(),
                minutesUntilNext = null,
                totalCompleted = completedCount,
                totalSessions = source.size
            )
        }

        if (todayIso > LAST_DATE_ISO) {
            return FieldLiveStatus(
                phase = FieldPhase.COMPLETED,
                currentDayNumber = TOTAL_DAYS,
                daysUntilStart = 0,
                activeSession = null,
                nextSession = null,
                minutesUntilNext = null,
                totalCompleted = completedCount,
                totalSessions = source.size
            )
        }

        val todaySessions = source.filter { it.dateIso == todayIso }
            .sortedBy { it.sortOrder }
        val currentDay = todaySessions.firstOrNull()?.dayNumber ?: 1

        // Prefer the latest-starting overlapping session if two overlap (e.g., Day 9 Tour + Lunch)
        val active = todaySessions
            .filter { nowMinutes in it.startMinuteOfDay..it.endMinuteOfDay }
            .maxByOrNull { it.startMinuteOfDay }

        val next = todaySessions
            .firstOrNull { it.startMinuteOfDay > nowMinutes }
            ?: source.firstOrNull { it.dateIso > todayIso }

        val minsUntilNext = if (next != null && next.dateIso == todayIso) {
            (next.startMinuteOfDay - nowMinutes).coerceAtLeast(0)
        } else null

        return FieldLiveStatus(
            phase = FieldPhase.ACTIVE,
            currentDayNumber = currentDay,
            daysUntilStart = 0,
            activeSession = active,
            nextSession = next,
            minutesUntilNext = minsUntilNext,
            totalCompleted = completedCount,
            totalSessions = source.size
        )
    }

    fun formatCountdown(minutes: Int, isBangla: Boolean): String {
        if (minutes <= 0) return if (isBangla) "এখনই শুরু" else "Starting now"
        val h = minutes / 60
        val m = minutes % 60
        return if (isBangla) {
            when {
                h == 0 -> "${m} মিনিট পর"
                m == 0 -> "${h} ঘণ্টা পর"
                else -> "${h} ঘণ্টা ${m} মি. পর"
            }
        } else {
            when {
                h == 0 -> "in ${m}m"
                m == 0 -> "in ${h}h"
                else -> "in ${h}h ${m}m"
            }
        }
    }
}
