package com.tongwen.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Dates {

    private fun fmt() = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)

    fun today(): String = fmt().format(Date())

    /** 返回 date 距今天数；无法解析时返回一个很大的数，保证不会被时间窗选中 */
    fun daysAgo(date: String): Int {
        if (date.length < 10) return 9999
        return try {
            val d = fmt().parse(date.substring(0, 10)) ?: return 9999
            val c = Calendar.getInstance()
            c.set(Calendar.HOUR_OF_DAY, 0)
            c.set(Calendar.MINUTE, 0)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            ((c.timeInMillis - d.time) / 86_400_000L).toInt()
        } catch (e: Exception) {
            9999
        }
    }

    fun stamp(ts: Long): String = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ts))

    /** 自定义时间窗界面用的日期选择 */
    fun parseOr(date: String, fallbackDaysAgo: Int): String {
        if (date.length >= 10) return date.substring(0, 10)
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -fallbackDaysAgo)
        return fmt().format(c.time)
    }
}
