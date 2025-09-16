package com.ozonic.offnbuy.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Returns a relative date header (e.g., "Today", "Yesterday") for a given timestamp.
 * If the date is older, it returns a formatted date string.
 *
 * @param timestamp The timestamp in milliseconds.
 * @return A string representing the relative date.
 */
fun getRelativeDateHeader(timestamp: Long): String {
    val calendar = Calendar.getInstance()
    val today = calendar.get(Calendar.DAY_OF_YEAR)
    val year = calendar.get(Calendar.YEAR)

    calendar.timeInMillis = timestamp
    val notificationDay = calendar.get(Calendar.DAY_OF_YEAR)
    val notificationYear = calendar.get(Calendar.YEAR)

    return when {
        notificationYear == year && notificationDay == today -> "Today"
        notificationYear == year && notificationDay == today - 1 -> "Yesterday"
        else -> SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date(timestamp))
    }
}