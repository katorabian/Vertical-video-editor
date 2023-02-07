package com.katorabian.editor.core.helpers

import android.content.res.Resources
import com.katorabian.editor.R
import com.katorabian.editor.model.EMPTY_STRING
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.*

object DateHelper {
    private const val ISO_8601_24H_FULL_FORMAT = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"
    private const val HH_mm = "HH:mm"
    private const val dd_MM_yy = "dd.MM.yy"
    private const val dd_MM_yyyy = "dd.MM.yyyy"
    private const val dd_MMM_yyyy = "dd MMM. yyyy"
    private const val dd_MM = "dd.MM"
    private const val MMM = "MMM"
    private const val d = "d"

    private val formatterTime: DateTimeFormatter =
        DateTimeFormatter.ofPattern(HH_mm).withZone(ZoneId.of("UTC"))
    private val formatterDate: DateTimeFormatter =
        DateTimeFormatter.ofPattern(dd_MM_yy).withZone(ZoneId.of("UTC"))
    private val formatterIso: DateTimeFormatter =
        DateTimeFormatter.ofPattern(ISO_8601_24H_FULL_FORMAT).withZone(ZoneId.of("UTC"))
    private val formatterDateDM: DateTimeFormatter =
        DateTimeFormatter.ofPattern(dd_MM).withZone(ZoneId.of("UTC"))
    private val formatterFullDate: DateTimeFormatter =
        DateTimeFormatter.ofPattern(dd_MM_yyyy).withZone(ZoneId.of("UTC"))
    private val formatterShortMonth: DateTimeFormatter =
        DateTimeFormatter.ofPattern(MMM).withZone(ZoneId.of("UTC"))
    private val formatterDay: DateTimeFormatter =
        DateTimeFormatter.ofPattern(d).withZone(ZoneId.of("UTC"))
    private val formatterFullDateShortMonth: DateTimeFormatter =
        DateTimeFormatter.ofPattern(dd_MMM_yyyy).withZone(ZoneId.of("UTC"))

    val today: String by lazy {
        LocalDate.now().toDateString() ?: ""
    }

    val simpleCurrentDay: String
        get() = SimpleDateFormat(DateHelper.ISO_8601_24H_FULL_FORMAT, Locale.ROOT).format(Date())

    fun String.toDateString(): String? {
        return toDateTime()?.toLocalDate()?.toDateString()
    }

    fun String.toLocalDateFull(): LocalDate? {
        return LocalDate.parse(this, formatterFullDate)
    }

    fun String.toFullDateString(): String? {
        return toDateTime()?.toLocalDate()?.toFullDateString()
    }

    fun String.toDateStringDM(): String? {
        return toDateTime()?.toLocalDate()?.toDateDMString()
    }

    fun String.toShortMonthDateString(): String? {
        return toDateTime()?.toLocalDate()?.toShortMonthDateString()
    }

    fun String.toFullDateShortMonthDateString(): String? {
        return toDateTime()?.toLocalDate()?.toFullDataShortMonthDateString()
    }

    fun String.toDayDateString(): String? {
        return toDateTime()?.toLocalDate()?.toDayDateString()
    }

    fun String.toTimeString(): String? {
        return toDateTime()?.toLocalTime()?.toTimeString()
    }

    fun String.toLocalTime(): LocalTime {
        return LocalTime.parse(this, formatterTime)
    }

    fun String.toLocalDate(): LocalDate {
        return LocalDate.parse(this, formatterDate)
    }

    fun String.toDateTime(): LocalDateTime? {
        return try {
            ZonedDateTime.parse(this, formatterIso)
                .withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
        } catch (e: Exception) {
            val dateFormat: DateFormat = SimpleDateFormat(ISO_8601_24H_FULL_FORMAT, Locale.ROOT)

            val result = LocalDateTime.ofInstant(kotlin.runCatching {
                dateFormat.parse(this)?.let {
                    GregorianCalendar().apply {
                        time = it
                        add(Calendar.HOUR_OF_DAY, 7)
                    }
                }?.time
            }.getOrElse { Date() }?.toInstant(), ZoneId.systemDefault())
            result
        }
    }

    fun ZonedDateTime.toIsoString(): String {
        return format(formatterIso)
    }

    fun LocalTime.toTimeString(): String {
        return format(formatterTime)
    }

    fun LocalDate.toDateString(): String? {
        return format(formatterDate)
    }

    fun LocalDate.toFullDateString(): String {
        return format(formatterFullDate)
    }

    fun LocalDate.toDateDMString(): String? {
        return format(formatterDateDM)
    }

    fun LocalDate.toShortMonthDateString(): String? {
        return format(formatterShortMonth)
    }

    fun LocalDate.toFullDataShortMonthDateString(): String? {
        return format(formatterFullDateShortMonth)
    }

    fun LocalDate.toDayDateString(): String? {
        return format(formatterDay)
    }

    fun Int.toDurationVideoString(): String? {
        return kotlin.runCatching {
            (this / 60000).toString().padStart(2, '0') + ":" + ((this / 1000) % 60).toString()
                .padStart(2, '0')
        }.getOrDefault(EMPTY_STRING)
    }

    fun String.measureElapsedIsoTime(): TimeElapsed? {
        return toDateTime()?.let {
            val start = it
            val end = LocalDateTime.now()
            //diff in Seconds
            val diffInMillis: Long = end.atZone(ZoneId.systemDefault())
                .toEpochSecond() - start.atZone(ZoneId.systemDefault()).toEpochSecond()
            val seconds = TimeElapsed(diffInMillis, TimeElapsedStage.SECONDS)
            val minutes = TimeElapsed(seconds.timeCount / 60, TimeElapsedStage.MINUTES)
            val hours = TimeElapsed(minutes.timeCount / 60, TimeElapsedStage.HOURS)
            val days = TimeElapsed(hours.timeCount / 24, TimeElapsedStage.DAYS)
            val months = TimeElapsed(days.timeCount / 24, TimeElapsedStage.MONTHS)
            val years = TimeElapsed(months.timeCount / 24, TimeElapsedStage.YEARS)

            val times = listOf(years, months, days, hours, minutes, seconds)

            times.forEach { if (it.timeCount > 0) return it }
            return TimeElapsed(0, TimeElapsedStage.NOW)
        }
    }


    fun String.measureElapsedIsoTimestamp(): Long? {
        return toDateTime()?.let {
            val start = it
            val end = LocalDateTime.now()

            val diffInMillis: Long = end.atZone(ZoneId.systemDefault())
                .toEpochSecond() - start.atZone(ZoneId.systemDefault()).toEpochSecond()
            return diffInMillis
        }
    }

    data class TimeElapsed(
        val timeCount: Long, val timeStage: TimeElapsedStage
    )

    enum class TimeElapsedStage {
        YEARS, MONTHS, DAYS, HOURS, MINUTES, SECONDS, NOW
    }

    fun timeElapsedString(resources: Resources, dataTime: String): String? {
        return dataTime.measureElapsedIsoTime()?.let { timeElapsed ->
            val plural = when (timeElapsed.timeStage) {
                TimeElapsedStage.YEARS -> R.plurals.years
                TimeElapsedStage.MONTHS -> R.plurals.months
                TimeElapsedStage.DAYS -> R.plurals.days
                TimeElapsedStage.HOURS -> R.plurals.hours
                TimeElapsedStage.MINUTES -> R.plurals.minutes
                TimeElapsedStage.SECONDS -> R.plurals.seconds
                TimeElapsedStage.NOW -> null
            }

            plural?.let {
                resources.getQuantityString(
                    it, timeElapsed.timeCount.toInt(), timeElapsed.timeCount
                )
            } ?: resources.getString(R.string.just_now)
        }
    }
}