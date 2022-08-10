package com.katorabian.editor.core.helpers

import android.content.res.Resources
import com.katorabian.editor.base.EMPTY_STRING
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateHelper {
    private val RU_LOCALE: Locale = Locale.forLanguageTag("RU")
    private val formatterTime: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", RU_LOCALE)
    private val formatterDate: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd.MM.yy", RU_LOCALE)
    private val formatterIso: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", RU_LOCALE)
            .withZone(ZoneId.of("UTC"))
    private val formatterFullDateShortMonth: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM. yyyy", RU_LOCALE)

    fun String.toDateTime(): LocalDateTime? {
        return try {
            ZonedDateTime.parse(this, formatterIso)
                .withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
        } catch (_: Exception) {
            runCatching { LocalDateTime.parse(this) }.getOrNull()
        }
    }

    fun String.toDateString(): String? {
        return toDateTime()?.toLocalDate()?.format(formatterDate)
    }

    fun String.toFullDateShortMonthDateString(): String? {
        return toDateTime()?.toLocalDate()?.format(formatterFullDateShortMonth)
    }

    fun String.toTimeString(): String? {
        return toDateTime()?.toLocalTime()?.format(formatterTime)
    }

    fun LocalTime.toTimeString(): String = format(formatterTime)

    fun LocalDate.toDateString(): String = format(formatterDate)

    fun timeElapsedString(resources: Resources, dataTime: String): String {
        return dataTime.toDateString() ?: dataTime.ifBlank { EMPTY_STRING }
    }
}