package dev.victorstein.reycast.android

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Instances
import dev.victorstein.reycast.core.Agenda
import java.time.ZonedDateTime

/** Event instances around today from every visible calendar; [Agenda] decides which are today's. */
class CalendarSource(private val context: Context, private val skippedCalendars: List<String>) {
    /** Null without calendar permission. */
    fun around(now: ZonedDateTime): List<Agenda.Event>? {
        if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return null
        val day = now.toLocalDate()
        // A day either side: all-day events sit at UTC midnight, hours away from the local day.
        val from = day.minusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        val to = day.plusDays(2).atStartOfDay(now.zone).toInstant().toEpochMilli()
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
        }.build()
        val projection = arrayOf(Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.DISPLAY_COLOR)
        val events = mutableListOf<Agenda.Event>()
        val skip = if (skippedCalendars.isEmpty()) "" else " AND ${Instances.CALENDAR_DISPLAY_NAME} NOT IN (${skippedCalendars.joinToString(",") { "?" }})"
        context.contentResolver.query(uri, projection, "${Instances.VISIBLE} = 1$skip", skippedCalendars.toTypedArray(), null)?.use { c ->
            while (c.moveToNext()) {
                events += Agenda.Event(
                    id = c.getLong(0),
                    title = c.getString(1).orEmpty(),
                    beginMs = c.getLong(2),
                    endMs = c.getLong(3),
                    allDay = c.getInt(4) == 1,
                    color = c.getInt(5),
                )
            }
        }
        return events
    }

}
