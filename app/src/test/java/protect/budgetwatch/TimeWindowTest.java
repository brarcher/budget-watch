package protect.budgetwatch;

import org.junit.Test;

import java.util.Calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TimeWindowTest
{
    @Test
    public void ytdUsesFullYearMultiplierOfTwelve()
    {
        TimeWindow ytd = TimeWindow.yearToDate();
        assertEquals(TimeWindow.Mode.YTD, ytd.mode);
        assertEquals(12, ytd.budgetMonthMultiplier);
        assertFalse(ytd.supportsStepping());
        assertTrue(ytd.startMs <= ytd.endMs);
    }

    @Test
    public void yearWindowSpansFullCalendarYearAndStepsByYear()
    {
        TimeWindow y2026 = TimeWindow.forYear(2026);
        assertEquals(TimeWindow.Mode.YEAR, y2026.mode);
        assertEquals(2026, y2026.year);
        assertEquals(12, y2026.budgetMonthMultiplier);
        assertTrue(y2026.supportsStepping());

        TimeWindow y2025 = y2026.step(-1);
        assertEquals(TimeWindow.Mode.YEAR, y2025.mode);
        assertEquals(2025, y2025.year);
        assertEquals(12, y2025.budgetMonthMultiplier);
    }

    @Test
    public void monthSteppingMovesAcrossYearBoundary()
    {
        TimeWindow jan2026 = TimeWindow.forMonth(2026, Calendar.JANUARY);
        assertEquals(1, jan2026.budgetMonthMultiplier);
        TimeWindow dec2025 = jan2026.step(-1);
        assertEquals(2025, dec2025.year);
        assertEquals(Calendar.DECEMBER, dec2025.month);
        assertEquals(1, dec2025.budgetMonthMultiplier);
    }

    @Test
    public void customRangeCountsSpannedMonths()
    {
        long start = CalendarUtil.getStartOfMonthMs(2026, Calendar.JANUARY);
        long end = CalendarUtil.getEndOfMonthMs(2026, Calendar.MARCH);
        TimeWindow q1 = TimeWindow.custom(start, end);
        assertEquals(TimeWindow.Mode.CUSTOM, q1.mode);
        assertEquals(3, q1.budgetMonthMultiplier);
        assertFalse(q1.supportsStepping());
    }
}
