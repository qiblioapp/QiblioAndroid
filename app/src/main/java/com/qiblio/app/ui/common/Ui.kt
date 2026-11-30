package com.qiblio.app.ui.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.widget.Toast
import com.qiblio.app.R
import com.qiblio.app.domain.hijri.HijriDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Emits the current time every [periodMs] milliseconds. */
fun tickerFlow(periodMs: Long = 1_000L): Flow<Long> = flow {
    while (true) {
        emit(System.currentTimeMillis())
        delay(periodMs)
    }
}

/**
 * Locale-aware formatting (§15/§22). Patterns come from the locale (Android's CLDR data: e.g. "a h:mm"
 * in Korean, "h:mm a" in English) and digits follow the locale's numbering system (Arabic-Indic for
 * "ar-EG", Persian for "fa", Bengali for "bn", Latin for "ar-MA"), the same as Android's own apps.
 * Any pattern java.time cannot parse falls back to the previous fixed pattern.
 */
object Formatters {
    fun time(context: Context, time: ZonedDateTime): String {
        val locale = currentLocale(context)
        val is24 = DateFormat.is24HourFormat(context)
        val fallback = if (is24) "HH:mm" else "h:mm a"
        val best = runCatching { DateFormat.getBestDateTimePattern(locale, if (is24) "Hm" else "hm") }.getOrNull()
        for (pattern in listOfNotNull(best, fallback)) {
            val text = runCatching { styled(DateTimeFormatter.ofPattern(pattern, locale), locale).format(time) }.getOrNull()
            if (text != null) return text
        }
        return DateTimeFormatter.ofPattern(fallback, locale).format(time)
    }

    fun fullDate(context: Context, date: LocalDate): String =
        format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL), currentLocale(context), date)

    fun mediumDate(context: Context, date: LocalDate): String =
        format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM), currentLocale(context), date)

    fun dayMonth(context: Context, date: LocalDate): String {
        val locale = currentLocale(context)
        val pattern = runCatching { DateFormat.getBestDateTimePattern(locale, "dMMM") }.getOrDefault("d MMM")
        return runCatching { format(DateTimeFormatter.ofPattern(pattern), locale, date) }
            .getOrElse { DateTimeFormatter.ofPattern("d MMM", locale).format(date) }
    }

    fun weekdayShort(context: Context, date: LocalDate): String =
        format(DateTimeFormatter.ofPattern("EEE"), currentLocale(context), date)

    /** Integer in the locale's digits and grouping (e.g. "١٬٢٣٤" in Arabic, "1.234" in Turkish). */
    fun number(context: Context, value: Long): String = java.text.NumberFormat.getIntegerInstance(currentLocale(context)).format(value)

    private fun styled(formatter: DateTimeFormatter, locale: Locale): DateTimeFormatter =
        formatter.withLocale(locale).withDecimalStyle(java.time.format.DecimalStyle.of(locale))

    private fun format(formatter: DateTimeFormatter, locale: Locale, date: LocalDate): String =
        runCatching { styled(formatter, locale).format(date) }.getOrElse { formatter.withLocale(locale).format(date) }

    fun hijri(context: Context, date: HijriDate): String {
        val months = context.resources.getStringArray(R.array.hijri_months)
        val month = months.getOrNull(date.month - 1) ?: date.month.toString()
        return context.getString(R.string.hijri_date_format, date.day, month, date.year)
    }

    fun hijriMonth(context: Context, month: Int): String =
        context.resources.getStringArray(R.array.hijri_months).getOrNull(month - 1) ?: month.toString()

    fun currentLocale(context: Context): Locale = context.resources.configuration.locales[0] ?: Locale.getDefault()

    /** Date and time of an instant (e.g. "when were these results fetched"), in the device time zone. */
    fun dateTime(context: Context, epochMillis: Long): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(currentLocale(context))
            .format(java.time.Instant.ofEpochMilli(epochMillis).atZone(java.time.ZoneId.systemDefault()))
}

fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text + "\n\n— " + context.getString(R.string.share_signature))
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.action_share)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.app_name), text))
    Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
}
