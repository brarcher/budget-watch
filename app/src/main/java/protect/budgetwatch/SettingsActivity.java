package protect.budgetwatch;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Currency;
import java.util.Locale;

/**
 * Clean Material 3 Settings screen for Appearance, Currency Symbol, and Default Budget Period.
 */
public class SettingsActivity extends AppCompatActivity
{
    private TextView themeValue;
    private TextView currencyValue;
    private TextView defaultPeriodValue;

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.settings_activity);
        AppPreferences.applySystemBarAppearance(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        themeValue = findViewById(R.id.themeValue);
        currencyValue = findViewById(R.id.currencyValue);
        defaultPeriodValue = findViewById(R.id.defaultPeriodValue);

        findViewById(R.id.rowTheme).setOnClickListener(v -> showThemeDialog());
        findViewById(R.id.rowCurrency).setOnClickListener(v -> showCurrencyDialog());
        findViewById(R.id.rowDefaultPeriod).setOnClickListener(v -> showDefaultPeriodDialog());

        refreshLabels();
    }

    private void refreshLabels()
    {
        String theme = AppPreferences.getThemeMode(this);
        if (AppPreferences.THEME_LIGHT.equals(theme))
        {
            themeValue.setText(R.string.themeLight);
        }
        else if (AppPreferences.THEME_DARK.equals(theme))
        {
            themeValue.setText(R.string.themeDark);
        }
        else
        {
            themeValue.setText(R.string.themeSystem);
        }

        String currency = AppPreferences.getCurrencySetting(this);
        if (AppPreferences.CURRENCY_NONE.equals(currency))
        {
            currencyValue.setText(R.string.currencyNone);
        }
        else if (AppPreferences.CURRENCY_AUTO.equals(currency))
        {
            currencyValue.setText(getString(R.string.currencyAuto, getDeviceCurrencySymbol()));
        }
        else
        {
            currencyValue.setText(currency);
        }

        String period = AppPreferences.getDefaultTimeWindow(this);
        defaultPeriodValue.setText(AppPreferences.WINDOW_YTD.equals(period)
                ? R.string.windowYtd
                : R.string.windowThisMonth);
    }

    private String getDeviceCurrencySymbol()
    {
        try
        {
            return Currency.getInstance(Locale.getDefault()).getSymbol(Locale.getDefault());
        }
        catch (Exception e)
        {
            return "$";
        }
    }

    private void showThemeDialog()
    {
        final String[] values = {
                AppPreferences.THEME_SYSTEM,
                AppPreferences.THEME_LIGHT,
                AppPreferences.THEME_DARK
        };
        final String[] labels = {
                getString(R.string.themeSystem),
                getString(R.string.themeLight),
                getString(R.string.themeDark)
        };

        String current = AppPreferences.getThemeMode(this);
        int checked = 0;
        for (int i = 0; i < values.length; i++)
        {
            if (values[i].equals(current))
            {
                checked = i;
                break;
            }
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settingsAppearanceTitle)
                .setSingleChoiceItems(labels, checked, (dialog, which) ->
                {
                    AppPreferences.setThemeMode(this, values[which]);
                    refreshLabels();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showCurrencyDialog()
    {
        final String[] values = {
                AppPreferences.CURRENCY_AUTO,
                "$",
                "€",
                "£",
                "¥",
                "₹",
                AppPreferences.CURRENCY_NONE
        };
        final String[] labels = {
                getString(R.string.currencyAuto, getDeviceCurrencySymbol()),
                "$ (USD / CAD / AUD)",
                "€ (EUR)",
                "£ (GBP)",
                "¥ (JPY / CNY)",
                "₹ (INR)",
                getString(R.string.currencyNone)
        };

        String current = AppPreferences.getCurrencySetting(this);
        int checked = 0;
        for (int i = 0; i < values.length; i++)
        {
            if (values[i].equals(current))
            {
                checked = i;
                break;
            }
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settingsCurrencyTitle)
                .setSingleChoiceItems(labels, checked, (dialog, which) ->
                {
                    AppPreferences.setCurrencySetting(this, values[which]);
                    refreshLabels();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showDefaultPeriodDialog()
    {
        final String[] values = {
                AppPreferences.WINDOW_MONTH,
                AppPreferences.WINDOW_YTD
        };
        final String[] labels = {
                getString(R.string.windowThisMonth),
                getString(R.string.windowYtd)
        };

        String current = AppPreferences.getDefaultTimeWindow(this);
        int checked = AppPreferences.WINDOW_YTD.equals(current) ? 1 : 0;

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settingsDefaultPeriodTitle)
                .setSingleChoiceItems(labels, checked, (dialog, which) ->
                {
                    AppPreferences.setDefaultTimeWindow(this, values[which]);
                    refreshLabels();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
