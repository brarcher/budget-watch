package protect.budgetwatch;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import java.util.Calendar;

public class MainActivity extends AppCompatActivity implements BudgetsFragment.Host, TransactionsFragment.Host
{
    private static final String TAG = "BudgetWatch";
    private static final String TAG_BUDGETS = "tab_budgets";
    private static final String TAG_TRANSACTIONS = "tab_transactions";
    private static final String STATE_ACTIVE_TAB = "active_tab";

    private MaterialToolbar toolbar;
    private BottomNavigationView bottomNav;
    private ExtendedFloatingActionButton fabAddTransaction;
    private BudgetsFragment budgetsFragment;
    private TransactionsFragment transactionsFragment;
    private TransactionDatabaseChangedReceiver dbChangedReceiver;
    private int activeTabId = R.id.nav_budgets;

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private void registerDbChangedReceiver()
    {
        dbChangedReceiver = new TransactionDatabaseChangedReceiver();
        IntentFilter filter = new IntentFilter(TransactionDatabaseChangedReceiver.ACTION_DATABASE_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        {
            registerReceiver(dbChangedReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        }
        else
        {
            registerReceiver(dbChangedReceiver, filter);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        AppPreferences.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_activity);
        AppPreferences.applySystemBarAppearance(this);

        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        bottomNav = findViewById(R.id.bottomNav);
        fabAddTransaction = findViewById(R.id.fabAddTransaction);

        FragmentManager fm = getSupportFragmentManager();
        budgetsFragment = (BudgetsFragment) fm.findFragmentByTag(TAG_BUDGETS);
        transactionsFragment = (TransactionsFragment) fm.findFragmentByTag(TAG_TRANSACTIONS);

        if (budgetsFragment == null)
        {
            budgetsFragment = new BudgetsFragment();
        }
        if (transactionsFragment == null)
        {
            transactionsFragment = new TransactionsFragment();
        }

        if (savedInstanceState != null)
        {
            activeTabId = savedInstanceState.getInt(STATE_ACTIVE_TAB, R.id.nav_budgets);
        }

        if (!budgetsFragment.isAdded() && !transactionsFragment.isAdded())
        {
            fm.beginTransaction()
                    .add(R.id.fragmentContainer, transactionsFragment, TAG_TRANSACTIONS)
                    .hide(transactionsFragment)
                    .add(R.id.fragmentContainer, budgetsFragment, TAG_BUDGETS)
                    .commit();
        }

        bottomNav.setOnItemSelectedListener(item ->
        {
            switchToTab(item.getItemId());
            return true;
        });

        bottomNav.setSelectedItemId(activeTabId);
        switchToTab(activeTabId);

        fabAddTransaction.setOnClickListener(v -> launchNewTransaction());

        registerDbChangedReceiver();
    }

    private void switchToTab(int tabId)
    {
        activeTabId = tabId;
        FragmentManager fm = getSupportFragmentManager();
        Fragment show = tabId == R.id.nav_transactions ? transactionsFragment : budgetsFragment;
        Fragment hide = tabId == R.id.nav_transactions ? budgetsFragment : transactionsFragment;

        fm.beginTransaction()
                .hide(hide)
                .show(show)
                .commitNowAllowingStateLoss();

        if (toolbar != null)
        {
            toolbar.setTitle(tabId == R.id.nav_transactions ? R.string.transactionsTitle : R.string.app_name);
        }

        setFabExtended(true);

        if (tabId == R.id.nav_transactions && transactionsFragment.isAdded())
        {
            transactionsFragment.refreshData();
        }
        else if (budgetsFragment.isAdded())
        {
            budgetsFragment.refreshData();
        }
    }

    @Override
    public void setFabExtended(boolean extended)
    {
        if (fabAddTransaction == null)
        {
            return;
        }
        if (extended)
        {
            fabAddTransaction.extend();
        }
        else
        {
            fabAddTransaction.shrink();
        }
    }

    private void launchNewTransaction()
    {
        Intent intent = new Intent(this, TransactionViewActivity.class);
        int defaultType = DBHelper.TransactionDbIds.EXPENSE;
        if (activeTabId == R.id.nav_transactions && transactionsFragment != null && transactionsFragment.isAdded())
        {
            Integer activeType = transactionsFragment.getActiveTypeFilter();
            if (activeType != null)
            {
                defaultType = activeType;
            }
            String activeBudget = transactionsFragment.getActiveBudgetFilter();
            if (activeBudget != null)
            {
                intent.putExtra(TransactionViewActivity.EXTRA_INITIAL_BUDGET, activeBudget);
            }
        }
        intent.putExtra(TransactionViewActivity.EXTRA_TYPE, defaultType);
        startActivity(intent);
    }

    @Override
    public void openTransactionsForBudget(String budgetName, TimeWindow window)
    {
        transactionsFragment.applyBudgetAndWindowFilter(budgetName, window);
        bottomNav.setSelectedItemId(R.id.nav_transactions);
    }

    @Override
    protected void onResume()
    {
        super.onResume();
        if (dbChangedReceiver != null && dbChangedReceiver.hasChanged())
        {
            dbChangedReceiver.reset();
        }
        if (budgetsFragment != null && budgetsFragment.isAdded())
        {
            budgetsFragment.refreshData();
        }
        if (transactionsFragment != null && transactionsFragment.isAdded())
        {
            transactionsFragment.refreshData();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState)
    {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_ACTIVE_TAB, activeTabId);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu)
    {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item)
    {
        int id = item.getItemId();
        if (id == R.id.action_import_export)
        {
            startActivity(new Intent(this, ImportExportActivity.class));
            return true;
        }
        if (id == R.id.action_settings)
        {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        if (id == R.id.action_about)
        {
            showAboutDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showAboutDialog()
    {
        String version = "?";
        try
        {
            PackageManager pm = getPackageManager();
            if (pm != null)
            {
                PackageInfo info = pm.getPackageInfo(getPackageName(), 0);
                if (info.versionName != null)
                {
                    version = info.versionName;
                }
            }
        }
        catch (PackageManager.NameNotFoundException e)
        {
            Log.w(TAG, "Unable to read version name", e);
        }

        int year = Calendar.getInstance().get(Calendar.YEAR);
        String message = getString(R.string.debug_version_fmt, version)
                + "\n\n"
                + getString(R.string.app_copyright_fmt, year)
                + "\n"
                + getString(R.string.app_license);

        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.about_title_fmt, getString(R.string.app_name)))
                .setMessage(message)
                .setNeutralButton(R.string.viewSourceCode, (d, w) ->
                {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW,
                            Uri.parse(getString(R.string.app_webpage_url)));
                    startActivity(browserIntent);
                })
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    @Override
    protected void onDestroy()
    {
        if (dbChangedReceiver != null)
        {
            unregisterReceiver(dbChangedReceiver);
            dbChangedReceiver = null;
        }
        super.onDestroy();
    }
}
