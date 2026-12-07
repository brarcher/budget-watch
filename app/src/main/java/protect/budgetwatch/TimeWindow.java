package protect.budgetwatch;

import android.content.Context;
import android.os.Bundle;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Represents the active budget viewing period (Month, Last Month, YTD, Year, or Custom).
 */
final class TimeWindow
{
    enum Mode
    {
        THIS_MONTH,
        LAST_MONTH,
        MONTH,
        YTD,
        YEAR,
        CUSTOM
    }

    final Mode mode;
    final long startMs;
    final long endMs;
    final int year;
    final int month; // 0-indexed Calendar.MONTH
    final int budgetMonthMultiplier;

    private TimeWindow(Mode mode, long startMs, long endMs, int year, int month, int budgetMonthMultiplier)
    {
        this.mode = mode;
        this.startMs = startMs;
        this.endMs = endMs;
        this.year = year;
        this.month = month;
        this.budgetMonthMultiplier = Math.max(1, budgetMonthMultiplier);
    }

    static TimeWindow thisMonth()
    {
        Calendar now = Calendar.getInstance();
        int y = now.get(Calendar.YEAR);
        int m = now.get(Calendar.MONTH);
        return new TimeWindow(
                Mode.THIS_MONTH,
                CalendarUtil.getStartOfMonthMs(y, m),
                CalendarUtil.getEndOfMonthMs(y, m),
                y,
                m,
                1
        );
    }

    static TimeWindow lastMonth()
    {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.MONTH, -1);
        int y = cal.get(Calendar.YEAR);
        int m = cal.get(Calendar.MONTH);
        return new TimeWindow(
                Mode.LAST_MONTH,
                CalendarUtil.getStartOfMonthMs(y, m),
                CalendarUtil.getEndOfMonthMs(y, m),
                y,
                m,
                1
        );
    }

    static TimeWindow forMonth(int year, int month)
    {
        Calendar now = Calendar.getInstance();
        int curY = now.get(Calendar.YEAR);
        int curM = now.get(Calendar.MONTH);

        Calendar prev = Calendar.getInstance();
        prev.add(Calendar.MONTH, -1);

        Mode resolvedMode = Mode.MONTH;
        if (year == curY && month == curM)
        {
            resolvedMode = Mode.THIS_MONTH;
        }
        else if (year == prev.get(Calendar.YEAR) && month == prev.get(Calendar.MONTH))
        {
            resolvedMode = Mode.LAST_MONTH;
        }

        return new TimeWindow(
                resolvedMode,
                CalendarUtil.getStartOfMonthMs(year, month),
                CalendarUtil.getEndOfMonthMs(year, month),
                year,
                month,
                1
        );
    }

    /**
     * Year-to-date spending compared against the full 12-month annual budget.
     */
    static TimeWindow yearToDate()
    {
        Calendar now = Calendar.getInstance();
        int y = now.get(Calendar.YEAR);
        int m = now.get(Calendar.MONTH);
        int d = now.get(Calendar.DAY_OF_MONTH);
        return new TimeWindow(
                Mode.YTD,
                CalendarUtil.getStartOfYearMs(y),
                CalendarUtil.getEndOfDayMs(y, m, d),
                y,
                m,
                12
        );
    }

    static TimeWindow forYear(int year)
    {
        return new TimeWindow(
                Mode.YEAR,
                CalendarUtil.getStartOfYearMs(year),
                CalendarUtil.getEndOfYearMs(year),
                year,
                Calendar.JANUARY,
                12
        );
    }

    static TimeWindow custom(long startMs, long endMs)
    {
        Calendar startCal = Calendar.getInstance();
        startCal.setTimeInMillis(startMs);
        int startMonths = startCal.get(Calendar.YEAR) * 12 + startCal.get(Calendar.MONTH);

        Calendar endCal = Calendar.getInstance();
        endCal.setTimeInMillis(endMs);
        int endMonths = endCal.get(Calendar.YEAR) * 12 + endCal.get(Calendar.MONTH);

        int months = Math.max(1, endMonths - startMonths + 1);
        return new TimeWindow(
                Mode.CUSTOM,
                startMs,
                endMs,
                startCal.get(Calendar.YEAR),
                startCal.get(Calendar.MONTH),
                months
        );
    }

    boolean supportsStepping()
    {
        return mode == Mode.THIS_MONTH || mode == Mode.LAST_MONTH || mode == Mode.MONTH || mode == Mode.YEAR;
    }

    TimeWindow step(int delta)
    {
        if (mode == Mode.YEAR)
        {
            return forYear(year + delta);
        }
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.MONTH, month);
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.add(Calendar.MONTH, delta);
        return forMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH));
    }

    String getPeriodLabel(Context context)
    {
        if (mode == Mode.THIS_MONTH || mode == Mode.LAST_MONTH || mode == Mode.MONTH)
        {
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.YEAR, year);
            cal.set(Calendar.MONTH, month);
            cal.set(Calendar.DAY_OF_MONTH, 1);
            return new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.getTime());
        }
        if (mode == Mode.YEAR)
        {
            return String.valueOf(year);
        }
        if (mode == Mode.YTD)
        {
            SimpleDateFormat fmt = new SimpleDateFormat("MMM d", Locale.getDefault());
            String range = fmt.format(new Date(startMs)) + " – " + fmt.format(new Date(endMs)) + ", " + year;
            return context.getString(R.string.ytdPeriodSubtitle, range);
        }
        DateFormat df = DateFormat.getDateInstance(DateFormat.MEDIUM);
        String range = df.format(new Date(startMs)) + " – " + df.format(new Date(endMs));
        return context.getResources().getQuantityString(
                R.plurals.customPeriodSubtitle, budgetMonthMultiplier, range, budgetMonthMultiplier);
    }

    String getShortFilterLabel()
    {
        if (mode == Mode.THIS_MONTH || mode == Mode.LAST_MONTH || mode == Mode.MONTH)
        {
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.YEAR, year);
            cal.set(Calendar.MONTH, month);
            cal.set(Calendar.DAY_OF_MONTH, 1);
            return new SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(cal.getTime());
        }
        if (mode == Mode.YTD)
        {
            return "YTD " + year;
        }
        if (mode == Mode.YEAR)
        {
            return String.valueOf(year);
        }
        SimpleDateFormat fmt = new SimpleDateFormat("MMM d", Locale.getDefault());
        return fmt.format(new Date(startMs)) + " – " + fmt.format(new Date(endMs));
    }

    String getSummaryTitle(Context context)
    {
        if (mode == Mode.YTD)
        {
            return context.getString(R.string.ytdSpendingTitle);
        }
        if (mode == Mode.YEAR)
        {
            return context.getString(R.string.yearSpendingTitle, year);
        }
        if (mode == Mode.CUSTOM)
        {
            return context.getString(R.string.periodSpendingTitle);
        }
        return context.getString(R.string.monthlySpendingTitle);
    }

    private static final String KEY_MODE = "tw_mode";
    private static final String KEY_START = "tw_start";
    private static final String KEY_END = "tw_end";
    private static final String KEY_YEAR = "tw_year";
    private static final String KEY_MONTH = "tw_month";
    private static final String KEY_MULT = "tw_mult";

    void writeToBundle(Bundle out)
    {
        out.putString(KEY_MODE, mode.name());
        out.putLong(KEY_START, startMs);
        out.putLong(KEY_END, endMs);
        out.putInt(KEY_YEAR, year);
        out.putInt(KEY_MONTH, month);
        out.putInt(KEY_MULT, budgetMonthMultiplier);
    }

    static TimeWindow fromBundle(Bundle in)
    {
        if (in == null || !in.containsKey(KEY_MODE))
        {
            return null;
        }
        try
        {
            Mode mode = Mode.valueOf(in.getString(KEY_MODE));
            return new TimeWindow(
                    mode,
                    in.getLong(KEY_START),
                    in.getLong(KEY_END),
                    in.getInt(KEY_YEAR),
                    in.getInt(KEY_MONTH),
                    in.getInt(KEY_MULT, 1)
            );
        }
        catch (IllegalArgumentException e)
        {
            return null;
        }
    }
}
