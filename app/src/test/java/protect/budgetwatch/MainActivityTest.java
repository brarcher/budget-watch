package protect.budgetwatch;

import android.content.ComponentName;
import android.content.Intent;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowLog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class MainActivityTest
{
    @Before
    public void setUp()
    {
        ShadowLog.stream = System.out;
    }

    @Test
    public void launchesDirectlyIntoBudgetsTabWithBottomNav()
    {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().visible();
        MainActivity activity = controller.get();

        BottomNavigationView bottomNav = activity.findViewById(R.id.bottomNav);
        assertNotNull(bottomNav);
        assertEquals(R.id.nav_budgets, bottomNav.getSelectedItemId());

        View emptyBudgets = activity.findViewById(R.id.emptyBudgetsCard);
        assertNotNull(emptyBudgets);
        assertEquals(View.VISIBLE, emptyBudgets.getVisibility());

        MaterialButton newBudgetBtn = activity.findViewById(R.id.btnNewBudget);
        assertNotNull(newBudgetBtn);
        assertEquals(activity.getString(R.string.newBudgetButton), newBudgetBtn.getText().toString());
    }

    @Test
    public void fabLaunchesNewTransactionScreen()
    {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().visible();
        MainActivity activity = controller.get();

        ExtendedFloatingActionButton fab = activity.findViewById(R.id.fabAddTransaction);
        assertNotNull(fab);
        assertEquals(activity.getString(R.string.addTransactionFab), fab.getText().toString());
        fab.performClick();

        ShadowActivity shadowActivity = shadowOf(activity);
        Intent started = shadowActivity.getNextStartedActivity();
        assertNotNull(started);
        assertEquals(new ComponentName(activity, TransactionViewActivity.class), started.getComponent());
        assertEquals(DBHelper.TransactionDbIds.EXPENSE,
                started.getIntExtra(TransactionViewActivity.EXTRA_TYPE, -1));
    }

    @Test
    public void switchToTransactionsTabAndLiveSearchWorks()
    {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().visible();
        MainActivity activity = controller.get();

        DBHelper db = new DBHelper(activity);
        db.insertBudget("Groceries", 500);
        db.insertBudget("Utilities", 200);
        long now = System.currentTimeMillis();
        db.insertTransaction(DBHelper.TransactionDbIds.EXPENSE, "Trader Joe's", "Visa", "Groceries", 85.50, "fruit", now, "");
        db.insertTransaction(DBHelper.TransactionDbIds.EXPENSE, "Water Co", "Checking", "Utilities", 110.00, "bill", now, "");
        db.close();

        BottomNavigationView bottomNav = activity.findViewById(R.id.bottomNav);
        bottomNav.setSelectedItemId(R.id.nav_transactions);

        RecyclerView txList = activity.findViewById(R.id.transactionsRecyclerView);
        assertNotNull(txList);
        assertNotNull(txList.getAdapter());
        // 1 date header + 2 rows
        assertEquals(3, txList.getAdapter().getItemCount());

        EditText search = activity.findViewById(R.id.searchEditText);
        // Live search by budget name should work!
        search.setText("Groceries");
        // 1 date header + 1 matching row
        assertEquals(2, txList.getAdapter().getItemCount());
    }

    @Test
    public void toolbarLaunchesSettingsAndImportExport()
    {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().visible();
        MainActivity activity = controller.get();

        shadowOf(activity).clickMenuItem(R.id.action_settings);
        Intent settingsIntent = shadowOf(activity).getNextStartedActivity();
        assertNotNull(settingsIntent);
        assertEquals(new ComponentName(activity, SettingsActivity.class), settingsIntent.getComponent());

        shadowOf(activity).clickMenuItem(R.id.action_import_export);
        Intent backupIntent = shadowOf(activity).getNextStartedActivity();
        assertNotNull(backupIntent);
        assertEquals(new ComponentName(activity, ImportExportActivity.class), backupIntent.getComponent());
    }

    @Test
    public void ytdChipUsesAnnualBudgetMultiplier()
    {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().visible();
        MainActivity activity = controller.get();

        DBHelper db = new DBHelper(activity);
        db.insertBudget("Groceries", 500);
        db.close();

        controller.pause().resume();

        TextView summaryBudgetTotal = activity.findViewById(R.id.summaryBudgetTotal);
        assertTrue(summaryBudgetTotal.getText().toString().contains("500"));

        View ytdChip = activity.findViewById(R.id.chipYtd);
        ytdChip.performClick();

        // YTD must compare against full 12-month annual budget (500 * 12 = 6,000)
        assertTrue(summaryBudgetTotal.getText().toString().contains("6,000"));

        // Verify selected time window survives configuration change / dark mode recreation
        controller.recreate();
        MainActivity recreated = controller.get();
        TextView recreatedTotal = recreated.findViewById(R.id.summaryBudgetTotal);
        assertTrue(recreatedTotal.getText().toString().contains("6,000"));
    }

    @Test
    public void lightThemeUsesDarkNavigationBarIcons()
    {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().visible();
        MainActivity activity = controller.get();

        androidx.core.view.WindowInsetsControllerCompat insetsController =
                androidx.core.view.WindowCompat.getInsetsController(
                        activity.getWindow(), activity.getWindow().getDecorView());
        assertNotNull(insetsController);
        assertTrue(insetsController.isAppearanceLightNavigationBars());
        assertTrue(insetsController.isAppearanceLightStatusBars());
    }

    @Test
    @Config(qualifiers = "night")
    public void darkThemeUsesLightNavigationBarIcons()
    {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().visible();
        MainActivity activity = controller.get();

        androidx.core.view.WindowInsetsControllerCompat insetsController =
                androidx.core.view.WindowCompat.getInsetsController(
                        activity.getWindow(), activity.getWindow().getDecorView());
        assertNotNull(insetsController);
        assertTrue(!insetsController.isAppearanceLightNavigationBars());
        assertTrue(!insetsController.isAppearanceLightStatusBars());
    }

    @Test
    public void activeFilterChipsAppearAtFrontOfTransactionsBar()
    {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().visible();
        MainActivity activity = controller.get();

        activity.openTransactionsForBudget("Dining Out", TimeWindow.thisMonth());

        android.view.ViewGroup row = activity.findViewById(R.id.filterChipsRow);
        View activeBudget = activity.findViewById(R.id.chipActiveBudget);
        View dateFilter = activity.findViewById(R.id.chipDateFilter);
        View typeGroup = activity.findViewById(R.id.typeChipGroup);
        View budgetPicker = activity.findViewById(R.id.chipBudgetFilter);

        assertEquals(View.VISIBLE, activeBudget.getVisibility());
        assertEquals(View.VISIBLE, dateFilter.getVisibility());
        assertEquals(View.GONE, budgetPicker.getVisibility());

        assertTrue(row.indexOfChild(activeBudget) < row.indexOfChild(typeGroup));
        assertTrue(row.indexOfChild(dateFilter) < row.indexOfChild(typeGroup));
    }
}
