package com.example.ui.components

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object DateFormatters {
    private val frenchLocale = Locale.FRENCH

    val frenchDays = listOf("Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche")
    val frenchDaysShort = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")
    val frenchDaysLetter = listOf("L", "M", "M", "J", "V", "S", "D")
    val frenchMonths = listOf(
        "janvier", "février", "mars", "avril", "mai", "juin",
        "juillet", "août", "septembre", "octobre", "novembre", "décembre"
    )

    private val shortDateFmt = DateTimeFormatter.ofPattern("d MMM", frenchLocale)

    fun longDate(date: LocalDate): String {
        val dow = frenchDays[date.dayOfWeek.value - 1].lowercase(frenchLocale)
        val month = frenchMonths[date.monthValue - 1]
        return "$dow ${date.dayOfMonth} $month"
    }

    fun relativeDay(date: LocalDate, now: LocalDate = LocalDate.now()): String {
        val diff = ChronoUnit.DAYS.between(now, date)
        return when (diff) {
            0L -> "aujourd'hui"
            1L -> "demain"
            else -> longDate(date)
        }
    }

    fun formatMillisShort(millis: Long): String {
        val instant = java.time.Instant.ofEpochMilli(millis)
        val date = instant.atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        return date.format(shortDateFmt)
    }

    fun formatTime(time: LocalTime): String =
        String.format(Locale.US, "%02d:%02d", time.hour, time.minute)

    fun formatDurationMinutes(minutes: Int): String {
        val h = minutes / 60
        val r = minutes % 60
        return when {
            h > 0 && r > 0 -> "$h h ${String.format(Locale.US, "%02d", r)}"
            h > 0 -> "$h h"
            else -> "$r min"
        }
    }

    fun formatUntilMinutes(minutes: Long): String {
        if (minutes < 1) return "maintenant"
        if (minutes < 60) return "dans $minutes min"
        val h = minutes / 60
        val r = minutes % 60
        return if (h < 24) {
            "dans $h h" + if (r > 0) " ${String.format(Locale.US, "%02d", r)}" else ""
        } else {
            "dans ${h / 24} j"
        }
    }

    fun leadShort(minutes: Int): String = when {
        minutes == 0 -> "à l'heure"
        minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "$minutes min"
    }

    fun kindLabel(kind: String): String = when (kind) {
        "cours" -> "Cours"
        "revision" -> "Révision"
        "reveil" -> "Réveil"
        "devoir" -> "Devoir"
        "examen" -> "Examen"
        "tache" -> "Tâche"
        else -> kind
    }

    fun alarmDaysText(daysCsv: String): String {
        val days = daysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.sorted()
        val key = days.joinToString("")
        return when (key) {
            "1234567" -> "Tous les jours"
            "12345" -> "Lun–Ven"
            "67" -> "Week-end"
            "" -> "Aucun jour"
            else -> days.joinToString(" ") { frenchDaysShort[it - 1] }
        }
    }
}
