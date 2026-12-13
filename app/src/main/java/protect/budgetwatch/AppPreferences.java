package protect.budgetwatch;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.Window;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.util.Currency;
import java.util.Locale;

/**
 * Manages user preferences for theme, currency symbol, and default budget period.
 */
final class AppPreferences
{
    private static final String PREFS_NAME = "protect.budgetwatch.prefs";

    static final String KEY_THEME = "theme_mode";
    static final String KEY_CURRENCY = "currency_symbol";
    static final String KEY_DEFAULT_WINDOW = "default_time_window";

    static final String THEME_SYSTEM = "system";
    static final String THEME_LIGHT = "light";
    static final String THEME_DARK = "dark";

    static final String CURRENCY_AUTO = "auto";
    static final String CURRENCY_NONE = "none";

    static final String WINDOW_MONTH = "month";
    static final String WINDOW_YTD = "ytd";

    private AppPreferences()
    {
    }

    private static SharedPreferences prefs(Context context)
    {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    static String getThemeMode(Context context)
    {
        return prefs(context).getString(KEY_THEME, THEME_SYSTEM);
    }

    static void setThemeMode(Context context, String mode)
    {
        prefs(context).edit().putString(KEY_THEME, mode).apply();
        applyThemeMode(mode);
    }

    static void applyTheme(Context context)
    {
        applyThemeMode(getThemeMode(context));
    }

    static void applyThemeMode(String mode)
    {
        if (THEME_LIGHT.equals(mode))
        {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }
        else if (THEME_DARK.equals(mode))
        {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        }
        else
        {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    /**
     * Ensures status bar and 3-button navigation bar icons use dark foregrounds on light surfaces
     * and light foregrounds on dark surfaces, including under Android 15+ edge-to-edge mode.
     */
    static void applySystemBarAppearance(Activity activity)
    {
        int nightFlags = activity.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        boolean isLightMode = nightFlags != Configuration.UI_MODE_NIGHT_YES;
        Window window = activity.getWindow();
        if (window != null)
        {
            WindowInsetsControllerCompat controller =
                    WindowCompat.getInsetsController(window, window.getDecorView());
            if (controller != null)
            {
                controller.setAppearanceLightStatusBars(isLightMode);
                controller.setAppearanceLightNavigationBars(isLightMode);
            }
        }
    }

    static String getCurrencySetting(Context context)
    {
        return prefs(context).getString(KEY_CURRENCY, CURRENCY_AUTO);
    }

    static void setCurrencySetting(Context context, String setting)
    {
        prefs(context).edit().putString(KEY_CURRENCY, setting).apply();
    }

    static String getResolvedCurrencySymbol(Context context)
    {
        String setting = getCurrencySetting(context);
        if (CURRENCY_NONE.equals(setting))
        {
            return "";
        }
        if (CURRENCY_AUTO.equals(setting) || setting == null || setting.isEmpty())
        {
            try
            {
                Currency currency = Currency.getInstance(Locale.getDefault());
                String symbol = currency.getSymbol(Locale.getDefault());
                return symbol != null ? symbol : "$";
            }
            catch (Exception e)
            {
                return "$";
            }
        }
        return setting;
    }

    static String getDefaultTimeWindow(Context context)
    {
        return prefs(context).getString(KEY_DEFAULT_WINDOW, WINDOW_MONTH);
    }

    static void setDefaultTimeWindow(Context context, String window)
    {
        prefs(context).edit().putString(KEY_DEFAULT_WINDOW, window).apply();
    }
}
