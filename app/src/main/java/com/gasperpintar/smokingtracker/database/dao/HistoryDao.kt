package com.gasperpintar.smokingtracker.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.gasperpintar.smokingtracker.database.entity.History
import com.gasperpintar.smokingtracker.database.model.data.Basic
import com.gasperpintar.smokingtracker.database.model.data.Graph
import java.time.LocalDate

@Dao
interface HistoryDao: Base<History.Entity> {

    @Query(value = """
        SELECT * 
        FROM history
        ORDER BY createdAt DESC
    """)
    suspend fun all(): List<History.Entity>

    @Query(value = """
        SELECT *
        FROM history
        WHERE lent = 0
        ORDER BY
            CASE WHEN :ascending = 1 THEN createdAt END ASC,
            CASE WHEN :ascending = 0 THEN createdAt END DESC
        LIMIT 1
    """)
    suspend fun get(
        ascending: Boolean
    ): History.Entity?

    @Transaction
    suspend fun getToday(
        date: LocalDate
    ): Pair<Basic.Counts, List<History.Entry>> {
        return period(date) to day(date)
    }

    @Query(value = """
        WITH config AS (
            SELECT COALESCE(
                (SELECT dayEndMinutes FROM settings LIMIT 1), 0
            ) AS dayEndMinutes
        ),
        bounds AS (
            SELECT
                datetime(date(:date), '+' || dayEndMinutes || ' minutes') AS dayStart,
                datetime(date(:date, '+1 day'), '+' || dayEndMinutes || ' minutes') AS dayEnd,
                datetime(date(:date, '-' || ((CAST(strftime('%w', :date) AS INTEGER) + 6) % 7) || ' days'), '+' || dayEndMinutes || ' minutes') AS weekStart,
                datetime(date(:date, '-' || ((CAST(strftime('%w', :date) AS INTEGER) + 6) % 7) || ' days', '+7 days'), '+' || dayEndMinutes || ' minutes') AS weekEnd,
                datetime(date(:date, 'start of month'), '+' || dayEndMinutes || ' minutes') AS monthStart,
                datetime(date(:date, 'start of month', '+1 month'), '+' || dayEndMinutes || ' minutes') AS monthEnd
            FROM config
        )
        SELECT
            COUNT(CASE WHEN h.createdAt >= b.dayStart AND h.createdAt < b.dayEnd THEN 1 END) AS daily,
            COUNT(CASE WHEN h.createdAt >= b.weekStart AND h.createdAt < b.weekEnd THEN 1 END) AS weekly,
            COUNT(CASE WHEN h.createdAt >= b.monthStart AND h.createdAt < b.monthEnd THEN 1 END) AS monthly
        FROM history AS h
        CROSS JOIN bounds AS b
        WHERE h.createdAt >= MIN(b.weekStart, b.monthStart)
          AND h.createdAt < MAX(b.weekEnd, b.monthEnd)
    """)
    suspend fun period(
        date: LocalDate
    ): Basic.Counts

    @Query(value = """
        WITH config AS (
            SELECT COALESCE(
                (SELECT dayEndMinutes FROM settings LIMIT 1), 0
            ) AS dayEndMinutes
        ),
        bounds AS (
            SELECT
                dayEndMinutes,
                datetime(date(:date), '+' || dayEndMinutes || ' minutes') AS dayStart,
                datetime(date(:date, '+1 day'), '+' || dayEndMinutes || ' minutes') AS dayEnd
            FROM config
        )
        SELECT
            h.*,
            (strftime('%s', h.createdAt) - strftime('%s', (
                SELECT MAX(p.createdAt)
                FROM history AS p
                WHERE p.createdAt >= datetime(date(h.createdAt, '-' || b.dayEndMinutes || ' minutes'), '+' || b.dayEndMinutes || ' minutes') AND p.createdAt < h.createdAt
            ))) AS interval
        FROM history AS h
        CROSS JOIN bounds AS b
        WHERE h.createdAt >= b.dayStart AND h.createdAt < b.dayEnd
        ORDER BY h.createdAt DESC
    """)
    suspend fun day(
        date: LocalDate
    ): List<History.Entry>

    @Query(value = """
        SELECT COUNT(*)
        FROM history
        WHERE lent = 0
        AND createdAt >= datetime(date(:date), '+' || COALESCE((SELECT dayEndMinutes FROM settings LIMIT 1), 0) || ' minutes')
        AND createdAt < datetime(date(:date, '+1 day'), '+' || COALESCE((SELECT dayEndMinutes FROM settings LIMIT 1), 0) || ' minutes')
    """)
    suspend fun today(
        date: LocalDate
    ): Int

    @Query("""
        WITH
        config AS (
            SELECT
                COALESCE((SELECT dayEndMinutes FROM settings LIMIT 1), 0) AS dayEndMinutes,
                date(datetime('now', 'localtime', '-' || COALESCE((SELECT dayEndMinutes FROM settings LIMIT 1), 0) || ' minutes')) AS currentDay
        ),
        smoked AS (SELECT createdAt FROM history WHERE lent = 0),
        daily AS (
            SELECT
                date(datetime(h.createdAt, '-' || c.dayEndMinutes || ' minutes')) AS day,
                COUNT(*) AS cigarettes,
                SUM(COALESCE((
                    SELECT price
                    FROM costs
                    WHERE h.createdAt >= startDate AND h.createdAt < endDate
                    ORDER BY startDate DESC, endDate DESC
                    LIMIT 1
                ), 0)) AS spent
            FROM smoked h
            CROSS JOIN config c
            GROUP BY day
        ),
    
        gaps AS (
            SELECT
                (SELECT MAX(p.createdAt)
                    FROM history p
                    WHERE p.lent = 0 AND p.createdAt < h.createdAt
                ) AS pauseStart, h.createdAt AS pauseEnd
            FROM history h
            WHERE h.lent = 0
        ),
    
        longest_gap AS (
            SELECT pauseStart, pauseEnd
            FROM (SELECT pauseStart, pauseEnd, julianday(pauseEnd) - julianday(pauseStart) AS duration
                FROM gaps
                WHERE pauseStart IS NOT NULL
                UNION ALL
                SELECT (
                    SELECT MAX(createdAt) FROM smoked) AS pauseStart, datetime('now', 'localtime') AS pauseEnd, julianday(datetime('now', 'localtime')) - julianday((SELECT MAX(createdAt) FROM smoked)
                ) AS duration
                WHERE EXISTS (SELECT 1 FROM smoked)
            )
            ORDER BY duration DESC
            LIMIT 1
        )
    
        SELECT
            COALESCE((SELECT MAX(cigarettes) FROM daily), 0) AS maxCigarettes,
            (SELECT day
                FROM daily
                ORDER BY cigarettes DESC, day DESC
                LIMIT 1
            ) AS maxCigarettesDate,
    
            COALESCE((SELECT MIN(cigarettes)
                FROM daily
                CROSS JOIN config
                WHERE day < currentDay
            ), 0) AS minCigarettes,
            (SELECT day
                FROM daily
                CROSS JOIN config
                WHERE day < currentDay
                ORDER BY cigarettes ASC, day ASC
                LIMIT 1
            ) AS minCigarettesDate,
    
            COALESCE((SELECT AVG(cigarettes) FROM daily), 0) AS averageCigarettes,
            (SELECT COUNT(*) FROM smoked) AS totalCigarettes,
            (SELECT MIN(createdAt) FROM smoked) AS firstRecordDate,
            (SELECT pauseStart FROM longest_gap) AS longestPauseStart,
            (SELECT pauseEnd FROM longest_gap) AS longestPauseEnd,
            EXISTS(SELECT 1 FROM costs) AS hasCosts,
            COALESCE((SELECT SUM(spent) FROM daily), 0) AS totalSpent,
            COALESCE((SELECT SUM(spent) FROM daily CROSS JOIN config WHERE day = currentDay), 0) AS todaySpent,
            COALESCE((SELECT SUM(spent) FROM daily CROSS JOIN config WHERE substr(day, 1, 7) = substr(currentDay, 1, 7)), 0) AS monthSpent,
            CASE WHEN EXISTS(SELECT 1 FROM costs) THEN (SELECT day FROM daily ORDER BY spent DESC, day DESC LIMIT 1) ELSE NULL END AS mostExpensiveDay,
            CASE WHEN EXISTS(SELECT 1 FROM costs) THEN COALESCE((SELECT MAX(spent) FROM daily), 0) ELSE 0 END AS mostExpensiveDaySpent
    """)
    suspend fun basic(): Basic.Basic

    @Query(value = """
        SELECT
            [trigger] AS type,
            COUNT(*) AS value,
            CASE WHEN [trigger] = 'NO_REASON' THEN 0.0 ELSE COUNT(*) * 100.0 / (
                SELECT COUNT(*)
                FROM history
                WHERE lent = 0 AND [trigger] != 'NO_REASON'
            ) END AS percent,
            CASE WHEN [trigger] = (
                    SELECT [trigger]
                    FROM history
                    WHERE lent = 0 AND [trigger] != 'NO_REASON'
                    GROUP BY [trigger]
                    ORDER BY COUNT(*) DESC
                    LIMIT 1
                ) THEN 1 ELSE 0 END AS mostCommon
        FROM history
        WHERE lent = 0
        GROUP BY [trigger]
    """)
    suspend fun triggers(): List<Basic.Trigger>

    @Query(value = """
        WITH config AS (
            SELECT COALESCE(
                (SELECT dayEndMinutes FROM settings LIMIT 1), 0
            ) AS dayEndMinutes
        ),
        bounds AS (
            SELECT
                datetime(:date, '+' || dayEndMinutes || ' minutes') AS dayStart,
                datetime(:date, '+1 day', '+' || dayEndMinutes || ' minutes') AS dayEnd
            FROM config
        )
        SELECT
            CAST((strftime('%s', h.createdAt) - strftime('%s', b.dayStart)) / 3600 AS INTEGER) AS bucket,
            COUNT(*) AS quantity
        FROM history AS h
        CROSS JOIN bounds AS b
        WHERE h.lent = :lent AND h.createdAt >= b.dayStart AND h.createdAt < b.dayEnd
        GROUP BY bucket
        ORDER BY bucket
    """)
    suspend fun graphDay(
        date: LocalDate,
        lent: Boolean
    ): List<Graph.Bucket>

    @Query(value = """
        WITH
        config AS (
            SELECT COALESCE(
                (SELECT dayEndMinutes FROM settings LIMIT 1), 0
            ) AS dayEndMinutes
        ),
        firstEntry AS (
            SELECT MIN(createdAt) AS firstCreatedAt
            FROM history
            WHERE lent = :lent
        ),
        bounds AS (
            SELECT
                datetime(date(:date, '-' || ((CAST(strftime('%w', :date) AS INTEGER) + 6) % 7) || ' days'), '+' || c.dayEndMinutes || ' minutes') AS weekStart,
                datetime(date(datetime('now', 'localtime', '-' || c.dayEndMinutes || ' minutes')), '+' || c.dayEndMinutes || ' minutes') AS currentDayStart,
                datetime(date(f.firstCreatedAt, '-' || c.dayEndMinutes || ' minutes'), '+' || c.dayEndMinutes || ' minutes') AS firstEntryDayStart
            FROM config AS c
            CROSS JOIN firstEntry AS f
        ),
        days(day) AS (
            SELECT 0
            UNION ALL
            SELECT day + 1
            FROM days
            WHERE day < 6
        )
        SELECT
            days.day AS bucket,
            COUNT(h.createdAt) AS quantity
        FROM days
        CROSS JOIN bounds AS b
        LEFT JOIN history AS h
            ON h.lent = :lent
            AND h.createdAt >= datetime(b.weekStart, '+' || days.day || ' days')
            AND h.createdAt < datetime(b.weekStart, '+' || (days.day + 1) || ' days')
        WHERE datetime(b.weekStart, '+' || days.day || ' days') >= b.firstEntryDayStart AND datetime(b.weekStart, '+' || days.day || ' days') <= b.currentDayStart
        GROUP BY days.day
        ORDER BY days.day
    """)
    suspend fun graphWeek(
        date: LocalDate,
        lent: Boolean
    ): List<Graph.Bucket>

    @Query(value = """
        WITH config AS (
            SELECT COALESCE(
                (SELECT dayEndMinutes FROM settings LIMIT 1), 0
            ) AS dayEndMinutes
        ),
        firstEntry AS (
            SELECT MIN(createdAt) AS firstCreatedAt
            FROM history
            WHERE lent = :lent
        ),
        bounds AS (
            SELECT
                datetime(date(:date, 'start of month'), '+' || c.dayEndMinutes || ' minutes') AS monthStart,
                datetime(date(datetime('now', 'localtime', '-' || c.dayEndMinutes || ' minutes')), '+' || c.dayEndMinutes || ' minutes') AS currentDayStart,
                CAST(strftime('%d', date(:date, 'start of month', '+1 month', '-1 day')) AS INTEGER) AS monthDays,
                datetime(date(f.firstCreatedAt, '-' || c.dayEndMinutes || ' minutes'), '+' || c.dayEndMinutes || ' minutes') AS firstEntryDayStart
            FROM config AS c
            CROSS JOIN firstEntry AS f
        ),
        days(day) AS (
            SELECT 0
            UNION ALL
            SELECT day + 1
            FROM days
            CROSS JOIN bounds
            WHERE day + 1 < bounds.monthDays
        )
        SELECT
            days.day AS bucket,
            COUNT(h.createdAt) AS quantity
        FROM days
        CROSS JOIN bounds AS b
        LEFT JOIN history AS h
            ON h.lent = :lent
            AND h.createdAt >= datetime(b.monthStart, '+' || days.day || ' days')
            AND h.createdAt < datetime(b.monthStart, '+' || (days.day + 1) || ' days')
        WHERE datetime(b.monthStart, '+' || days.day || ' days') >= b.firstEntryDayStart AND datetime(b.monthStart, '+' || days.day || ' days') <= b.currentDayStart
        GROUP BY days.day
        ORDER BY days.day
    """)
    suspend fun graphMonth(
        date: LocalDate,
        lent: Boolean
    ): List<Graph.Bucket>

    @Query(value = """
        WITH config AS (
            SELECT COALESCE(
                (SELECT dayEndMinutes FROM settings LIMIT 1), 0
            ) AS dayEndMinutes
        ),
        firstEntry AS (
            SELECT MIN(createdAt) AS firstCreatedAt
            FROM history
            WHERE lent = :lent
        ),
        bounds AS (
            SELECT
                c.dayEndMinutes,
                datetime(date(:date, 'start of year'), '+' || c.dayEndMinutes || ' minutes') AS yearStart,
                datetime(date(datetime('now', 'localtime', '-' || c.dayEndMinutes || ' minutes'), 'start of month'), '+' || c.dayEndMinutes || ' minutes') AS currentMonthStart,
                datetime(date(f.firstCreatedAt, '-' || c.dayEndMinutes || ' minutes', 'start of month'), '+' || c.dayEndMinutes || ' minutes') AS firstEntryMonthStart
            FROM config AS c
            CROSS JOIN firstEntry AS f
        ),
        months(month) AS (
            SELECT 0
            UNION ALL
            SELECT month + 1
            FROM months
            WHERE month < 11
        )
        SELECT
            months.month AS bucket,
            COUNT(h.createdAt) AS quantity
        FROM months
        CROSS JOIN bounds AS b
        LEFT JOIN history AS h
            ON h.lent = :lent
            AND h.createdAt >= datetime(b.yearStart, '+' || months.month || ' months')
            AND h.createdAt < datetime(b.yearStart, '+' || (months.month + 1) || ' months')
        WHERE
            datetime(b.yearStart, '+' || months.month || ' months') >= b.firstEntryMonthStart
            AND datetime(b.yearStart, '+' || months.month || ' months') <= b.currentMonthStart
        GROUP BY months.month
        ORDER BY months.month
    """)
    suspend fun graphYear(
        date: LocalDate,
        lent: Boolean
    ): List<Graph.Bucket>

    @Query(value = """
        WITH params AS (
            SELECT :date AS selectedDate, :period AS selectedPeriod, :lent AS selectedLent
        ),
        config AS (
            SELECT
                p.selectedDate,
                p.selectedPeriod AS period,
                p.selectedLent AS lent,
                COALESCE((SELECT dayEndMinutes FROM settings LIMIT 1), 0) AS dayEndMinutes
            FROM params p
        ),
        bounds AS (
            SELECT *,
                CASE
                    WHEN period = 'DAILY' THEN date(selectedDate)
                    WHEN period = 'WEEKLY' THEN date(selectedDate, '-' || ((CAST(strftime('%w', selectedDate) AS INTEGER) + 6) % 7) || ' days')
                    WHEN period = 'MONTHLY' THEN date(selectedDate, 'start of month')
                    WHEN period = 'YEARLY' THEN date(selectedDate, 'start of year')
                END AS startDate,
                CASE
                    WHEN period = 'DAILY' THEN '+1 day'
                    WHEN period = 'WEEKLY' THEN '+7 days'
                    WHEN period = 'MONTHLY' THEN '+1 month'
                    WHEN period = 'YEARLY' THEN '+1 year'
                END AS duration,
                CASE
                    WHEN period = 'DAILY' THEN '-1 day'
                    WHEN period = 'WEEKLY' THEN '-7 days'
                    WHEN period = 'MONTHLY' THEN '-1 month'
                    WHEN period = 'YEARLY' THEN '-1 year'
                END AS previousDuration
            FROM config
        ),
        periodBounds AS (
            SELECT *,
                datetime(startDate, '+' || dayEndMinutes || ' minutes') AS currentStart,
                datetime(startDate, duration, '+' || dayEndMinutes || ' minutes') AS currentEnd,
                datetime(startDate, previousDuration, '+' || dayEndMinutes || ' minutes') AS previousStart
            FROM bounds
        ),
        grouped AS (
            SELECT
                CASE
                    WHEN b.period = 'DAILY' THEN strftime('%H', h.createdAt, '-' || b.dayEndMinutes || ' minutes')
                    WHEN b.period = 'WEEKLY' THEN date(h.createdAt, '-' || b.dayEndMinutes || ' minutes')
                    WHEN b.period = 'MONTHLY' THEN date(date(h.createdAt, '-' || b.dayEndMinutes || ' minutes'), '-' || ((CAST(strftime('%w', h.createdAt, '-' || b.dayEndMinutes || ' minutes') AS INTEGER) + 6) % 7) || ' days')
                    WHEN b.period = 'YEARLY' THEN strftime('%m', h.createdAt, '-' || b.dayEndMinutes || ' minutes')
                END AS bucket,
                COUNT(*) AS quantity
            FROM history h
            CROSS JOIN periodBounds b
            WHERE h.lent = b.lent AND h.createdAt >= b.currentStart AND h.createdAt < b.currentEnd
            GROUP BY bucket
        ),
        peak AS (
            SELECT bucket, quantity
            FROM grouped
            ORDER BY quantity DESC, bucket DESC
            LIMIT 1
        ),
        firstHistory AS (
            SELECT MIN(date(h.createdAt, '-' || b.dayEndMinutes || ' minutes')) AS firstDate
            FROM periodBounds b
            LEFT JOIN history h ON h.lent = b.lent
            WHERE b.period = 'YEARLY'
        ),
        month_bounds AS (
            SELECT
                CASE WHEN strftime('%Y', b.startDate) = strftime('%Y', f.firstDate) THEN CAST(strftime('%m', f.firstDate) AS INTEGER) ELSE 1 END AS startMonth,
                CASE WHEN strftime('%Y', b.startDate) = strftime('%Y', date('now', 'localtime', '-' || b.dayEndMinutes || ' minutes'))
                    THEN CAST(strftime('%m', date('now', 'localtime', '-' || b.dayEndMinutes || ' minutes')) AS INTEGER) ELSE 12
                END AS endMonth,
                strftime('%Y', b.startDate) AS selectedYear,
                strftime('%Y', date('now', 'localtime', '-' || b.dayEndMinutes || ' minutes')) AS currentYear,
                strftime('%Y', f.firstDate) AS firstYear
            FROM periodBounds b
            CROSS JOIN firstHistory f
            WHERE b.period = 'YEARLY'
        ),
        months(month) AS (
            SELECT startMonth
            FROM month_bounds
            WHERE firstYear IS NOT NULL AND selectedYear >= firstYear AND selectedYear <= currentYear AND startMonth <= endMonth
            UNION ALL
            SELECT month + 1
            FROM months
            CROSS JOIN month_bounds
            WHERE month < endMonth
        ),
        leastCandidates AS (
            SELECT bucket, quantity
            FROM grouped
            WHERE (SELECT period FROM periodBounds) <> 'YEARLY'
            UNION ALL
            SELECT
                printf('%02d', m.month) AS bucket,
                COALESCE(g.quantity, 0) AS quantity
            FROM months m
            LEFT JOIN grouped g ON g.bucket = printf('%02d', m.month)
        ),
        least AS (
            SELECT bucket, quantity
            FROM leastCandidates
            ORDER BY quantity ASC, bucket ASC
            LIMIT 1
        ),
        totals AS (
            SELECT
                (SELECT COUNT(*)
                    FROM history h
                    WHERE h.lent = b.lent AND h.createdAt >= b.currentStart AND h.createdAt < b.currentEnd
                ) AS currentTotal,
                (SELECT COUNT(*)
                    FROM history h
                    WHERE h.lent = b.lent AND h.createdAt >= b.previousStart AND h.createdAt < b.currentStart
                ) AS previousTotal
            FROM periodBounds b
        )
        SELECT
            CASE
                WHEN b.period = 'DAILY' THEN p.bucket || ':00'
                WHEN b.period = 'WEEKLY' THEN CAST(ROUND(t.currentTotal / 7.0, 1) AS TEXT)
                WHEN b.period = 'MONTHLY' THEN strftime('%d.%m', p.bucket) || ' - ' || strftime('%d.%m', p.bucket, '+6 days')
                WHEN b.period = 'YEARLY' THEN p.bucket
            END AS [first],
            CASE
                WHEN b.period = 'YEARLY' THEN l.bucket
                WHEN t.previousTotal = 0 AND t.currentTotal = 0 THEN '0'
                WHEN t.previousTotal = 0 AND t.currentTotal > 0 THEN '+100'
                ELSE CASE WHEN t.currentTotal > t.previousTotal THEN '+' ELSE '' END || CAST(ROUND((t.currentTotal - t.previousTotal) * 100.0 / t.previousTotal, 1) AS TEXT)
            END AS [second]
        FROM periodBounds b
        CROSS JOIN totals t
        LEFT JOIN peak p ON 1 = 1
        LEFT JOIN least l ON 1 = 1
    """)
    suspend fun graphStatistics(
        date: String,
        lent: Boolean,
        period: String
    ): Graph.Statistics

    @Query(value = """
        SELECT AVG(daily_sum)
            FROM (
                SELECT DATE(createdAt) as day, SUM(CASE WHEN lent = 0 THEN 1 ELSE 0 END) as daily_sum
                FROM history
                GROUP BY DATE(createdAt)
                HAVING daily_sum > 0
            )
        """
    )
    suspend fun getAveragePerDay(): Double

    @Query(value = """
        WITH RECURSIVE
        config AS (SELECT COALESCE((SELECT dayEndMinutes FROM settings LIMIT 1), 0) AS mins),
        bounds AS (
            SELECT
                mins, '-' || mins || ' minutes' AS minus_mod, '+' || mins || ' minutes' AS plus_mod,
                date(datetime('now', 'localtime', '-' || mins || ' minutes'), '-89 days') AS window_start,
                date(datetime('now', 'localtime', '-' || mins || ' minutes')) AS current_day
            FROM config
        ),
        filtered_history AS (
            SELECT date(datetime(h.createdAt, b.minus_mod)) AS day_str
            FROM history AS h
            CROSS JOIN bounds AS b
            WHERE h.lent = 0 AND h.createdAt >= datetime(b.window_start, b.plus_mod) AND h.createdAt < datetime(b.current_day, '+1 day', b.plus_mod)
        ),
        daily_counts AS (
            SELECT day_str, COUNT(*) AS qty
            FROM filtered_history
            GROUP BY day_str
        ),
        range_bounds AS (
            SELECT (SELECT MIN(day_str) FROM daily_counts) AS start_day, current_day
            FROM bounds
        ),
        days(day_str, current_day) AS (
            SELECT start_day, current_day
            FROM range_bounds
            WHERE start_day IS NOT NULL
            UNION ALL
            SELECT date(day_str, '+1 day'), current_day
            FROM days
            WHERE day_str < current_day
        )
        SELECT COALESCE(dc.qty, 0) AS quantity, datetime(d.day_str) AS date
        FROM days AS d
        LEFT JOIN daily_counts AS dc ON dc.day_str = d.day_str
        ORDER BY d.day_str ASC
    """)
    suspend fun forecast(): List<Graph.Entry>

    @Transaction
    suspend fun deleteAll() {
        delete()
        resetAutoIncrement()
    }

    @Query(value = """
        DELETE FROM history
    """)
    suspend fun delete()

    @Query(value = """
        DELETE FROM sqlite_sequence
        WHERE name = 'history'
    """)
    suspend fun resetAutoIncrement()
}