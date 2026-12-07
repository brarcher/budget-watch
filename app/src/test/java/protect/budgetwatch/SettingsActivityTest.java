package protect.budgetwatch;

import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class SettingsActivityTest
{
    @Before
    public void setUp()
    {
        ShadowLog.stream = System.out;
    }

    @Test
    public void displaysDefaultSettingsValues()
    {
        SettingsActivity activity = Robolectric.setupActivity(SettingsActivity.class);

        TextView themeValue = activity.findViewById(R.id.themeValue);
        TextView currencyValue = activity.findViewById(R.id.currencyValue);
        TextView defaultPeriodValue = activity.findViewById(R.id.defaultPeriodValue);

        assertNotNull(themeValue);
        assertNotNull(currencyValue);
        assertNotNull(defaultPeriodValue);

        assertEquals(activity.getString(R.string.themeSystem), themeValue.getText().toString());
        assertEquals(activity.getString(R.string.windowThisMonth), defaultPeriodValue.getText().toString());
    }

    @Test
    public void currencyPreferencePersistsAndFormats()
    {
        SettingsActivity activity = Robolectric.setupActivity(SettingsActivity.class);
        AppPreferences.setCurrencySetting(activity, "€");
        assertEquals("€1,200", CurrencyUtil.formatWhole(activity, 1200));
        assertEquals("-€12.50", CurrencyUtil.formatSignedTransaction(activity, DBHelper.TransactionDbIds.EXPENSE, 12.50));
        assertEquals("+€50.00", CurrencyUtil.formatSignedTransaction(activity, DBHelper.TransactionDbIds.REVENUE, 50.00));

        AppPreferences.setCurrencySetting(activity, AppPreferences.CURRENCY_NONE);
        assertEquals("1,200", CurrencyUtil.formatWhole(activity, 1200));
    }
}
