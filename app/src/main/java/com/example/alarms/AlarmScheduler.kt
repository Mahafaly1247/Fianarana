package com.example.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.AgendaItemEntity
import com.example.data.AlarmEntity
import com.example.data.ScheduleSlotEntity
import com.example.data.SubjectEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class AlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun rescheduleAll(
        alarms: List<AlarmEntity>,
        slots: List<ScheduleSlotEntity>,
        agendaItems: List<AgendaItemEntity>,
        subjectsById: Map<String, SubjectEntity>,
    ) {
        AlarmReceiver.ensureChannel(context)
        val now = LocalDateTime.now()

        // Schedule next occurrence for each enabled alarm
        alarms.forEach { alarm ->
            val reqCode = ("alarm:" + alarm.id).hashCode()
            if (!alarm.enabled) {
                cancel(reqCode)
                return@forEach
            }
            val time = runCatching { LocalTime.parse(alarm.timeStr) }.getOrNull() ?: return@forEach
            val days = alarm.daysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
            val next = nextOccurrence(now, time, days) ?: return@forEach
            scheduleAt(
                triggerAtMillis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                reqCode = reqCode,
                title = alarm.label.ifBlank { "Réveil" },
                subtitle = "Il est l'heure de se lever (${alarm.timeStr})"
            )
        }

        // Schedule next occurrence for weekly slots with alarm lead
        slots.forEach { slot ->
            val reqCode = ("slot:" + slot.id).hashCode()
            val lead = slot.alarmLeadMinutes
            if (lead == null) {
                cancel(reqCode)
                return@forEach
            }
            val start = runCatching { LocalTime.parse(slot.startTime) }.getOrNull() ?: return@forEach
            val subjName = subjectsById[slot.subjectId]?.name ?: "Cours"
            val next = nextOccurrence(now, start, setOf(slot.dayOfWeek))?.minusMinutes(lead.toLong())
                ?: return@forEach
            if (next.isAfter(now)) {
                val labelKind = if (slot.kind == "revision") "Révision" else "Cours"
                scheduleAt(
                    triggerAtMillis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    reqCode = reqCode,
                    title = "$labelKind · $subjName",
                    subtitle = if (lead > 0) "Commence dans $lead min (${slot.startTime})" else "C'est l'heure (${slot.startTime})"
                )
            }
        }

        // Schedule future agenda reminders
        agendaItems.forEach { item ->
            val reqCode = ("item:" + item.id).hashCode()
            val lead = item.alarmLeadMinutes
            if (item.done || lead == null || item.timeStr.isBlank()) {
                cancel(reqCode)
                return@forEach
            }
            val date = runCatching { LocalDate.parse(item.dateIso) }.getOrNull() ?: return@forEach
            val time = runCatching { LocalTime.parse(item.timeStr) }.getOrNull() ?: return@forEach
            val trigger = LocalDateTime.of(date, time).minusMinutes(lead.toLong())
            if (trigger.isAfter(now)) {
                scheduleAt(
                    triggerAtMillis = trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    reqCode = reqCode,
                    title = item.title,
                    subtitle = if (lead > 0) "Dans $lead min (${item.timeStr})" else "À ${item.timeStr}"
                )
            } else {
                cancel(reqCode)
            }
        }
    }

    fun scheduleSnooze(title: String, subtitle: String, minutes: Int) {
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        scheduleAt(triggerAt, ("snooze:" + title).hashCode(), title, subtitle)
    }

    private fun scheduleAt(triggerAtMillis: Long, reqCode: Int, title: String, subtitle: String) {
        val am = alarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_TITLE, title)
            putExtra(AlarmReceiver.EXTRA_SUBTITLE, subtitle)
            putExtra(AlarmReceiver.EXTRA_REQ_CODE, reqCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (e: SecurityException) {
            Log.w("AlarmScheduler", "Exact alarm not permitted, falling back to setAndAllowWhileIdle", e)
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } catch (_: Exception) {
            }
        } catch (e: Exception) {
            Log.w("AlarmScheduler", "Failed to schedule alarm", e)
        }
    }

    private fun cancel(reqCode: Int) {
        val am = alarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        am.cancel(pi)
        pi.cancel()
    }

    private fun nextOccurrence(now: LocalDateTime, time: LocalTime, allowedDays: Set<Int>): LocalDateTime? {
        if (allowedDays.isEmpty()) return null
        for (offset in 0L..7L) {
            val candidateDate = now.toLocalDate().plusDays(offset)
            if (allowedDays.contains(candidateDate.dayOfWeek.value)) {
                val candidate = LocalDateTime.of(candidateDate, time)
                if (candidate.isAfter(now)) return candidate
            }
        }
        return null
    }
}
