package protect.budgetwatch;

import android.content.Context;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Formats budget and transaction amounts with the user's configured currency symbol.
 */
final class CurrencyUtil
{
    private CurrencyUtil()
    {
    }

    static String formatWhole(Context context, int amount)
    {
        String symbol = AppPreferences.getResolvedCurrencySymbol(context);
        NumberFormat nf = NumberFormat.getIntegerInstance(Locale.getDefault());
        if (amount < 0)
        {
            return "-" + symbol + nf.format(Math.abs((long) amount));
        }
        return symbol + nf.format(amount);
    }

    static String formatDecimal(Context context, double amount)
    {
        String symbol = AppPreferences.getResolvedCurrencySymbol(context);
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.getDefault());
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        if (amount < 0)
        {
            return "-" + symbol + nf.format(Math.abs(amount));
        }
        return symbol + nf.format(amount);
    }

    static String formatSignedTransaction(Context context, int type, double value)
    {
        String formatted = formatDecimal(context, Math.abs(value));
        if (type == DBHelper.TransactionDbIds.REVENUE)
        {
            return "+" + formatted;
        }
        return "-" + formatted;
    }
}
