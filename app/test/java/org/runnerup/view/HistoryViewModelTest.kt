/*
 * Copyright (C) 2026 RunnerUp contributors
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.runnerup.view

import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryViewModelTest {
    private fun item(id: Long, start: String) = HistoryItem(
        id = id,
        startTime = LocalDateTime.parse(start).toEpochSecond(ZoneOffset.UTC),
        distance = null,
        time = null,
        sport = 0,
        avgHr = null,
    )

    private fun monthStarts(vararg items: HistoryItem, zone: String = "UTC") =
        HistoryViewModel.markMonths(items.toList(), TimeZone.getTimeZone(zone)).map { it.startsMonth }

    @Test
    fun firstActivityOfEachMonthIsMarked() {
        assertEquals(
            listOf(true, false, true),
            monthStarts(
                item(3, "2026-12-28T10:00:00"),
                item(2, "2026-12-01T10:00:00"),
                item(1, "2026-11-30T10:00:00"),
            ),
        )
    }

    @Test
    fun sameMonthOfAnotherYearIsMarked() {
        assertEquals(
            listOf(true, true),
            monthStarts(item(2, "2026-12-01T10:00:00"), item(1, "2025-12-01T10:00:00")),
        )
    }

    @Test
    fun monthIsInLocalTime() {
        assertEquals(
            listOf(true, false),
            monthStarts(
                item(2, "2026-12-01T03:00:00"),
                item(1, "2026-11-30T10:00:00"),
                zone = "America/Toronto",
            ),
        )
    }
}
