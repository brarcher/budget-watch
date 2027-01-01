package protect.budgetwatch;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Streamlined Material 3 screen for adding or directly editing a transaction (expense or revenue).
 */
public class TransactionViewActivity extends AppCompatActivity
{
    static final String EXTRA_TRANSACTION_ID = "id";
    static final String EXTRA_TYPE = "type";
    static final String EXTRA_INITIAL_BUDGET = "initial_budget";

    private DBHelper db;

    private MaterialButtonToggleGroup typeToggle;
    private TextView currencyPrefix;
    private EditText valueEdit;
    private TextInputLayout nameInputLayout;
    private TextInputEditText nameEdit;
    private AutoCompleteTextView budgetDropdown;
    private TextInputEditText dateEdit;
    private Chip chipToday;
    private Chip chipYesterday;
    private MaterialAutoCompleteTextView accountEdit;
    private TextInputEditText noteEdit;
    private MaterialButton saveButton;

    private int transactionId = -1;
    private boolean isEditing = false;
    private int transactionType = DBHelper.TransactionDbIds.EXPENSE;
    private long selectedDateMs;
    private String selectedBudgetValue = "";
    private final List<String> budgetLabels = new ArrayList<>();
    private final List<String> budgetValues = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.transaction_view_activity);
        AppPreferences.applySystemBarAppearance(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        db = new DBHelper(this);

        typeToggle = findViewById(R.id.transactionTypeToggle);
        currencyPrefix = findViewById(R.id.currencyPrefix);
        valueEdit = findViewById(R.id.valueEdit);
        nameInputLayout = findViewById(R.id.nameInputLayout);
        nameEdit = findViewById(R.id.nameEdit);
        budgetDropdown = findViewById(R.id.budgetDropdown);
        dateEdit = findViewById(R.id.dateEdit);
        chipToday = findViewById(R.id.chipToday);
        chipYesterday = findViewById(R.id.chipYesterday);
        accountEdit = findViewById(R.id.accountEdit);
        noteEdit = findViewById(R.id.noteEdit);
        saveButton = findViewById(R.id.btnSaveTransaction);

        nameEdit.addTextChangedListener(new TextWatcher()
        {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after)
            {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count)
            {
                if (nameInputLayout.getError() != null)
                {
                    nameInputLayout.setError(null);
                }
            }

            @Override
            public void afterTextChanged(Editable s)
            {
            }
        });

        String symbol = AppPreferences.getResolvedCurrencySymbol(this);
        if (symbol.isEmpty())
        {
            currencyPrefix.setVisibility(View.GONE);
        }
        else
        {
            currencyPrefix.setText(symbol);
        }

        transactionId = getIntent().getIntExtra(EXTRA_TRANSACTION_ID, -1);
        isEditing = transactionId >= 0;
        transactionType = getIntent().getIntExtra(EXTRA_TYPE, DBHelper.TransactionDbIds.EXPENSE);
        if (transactionType != DBHelper.TransactionDbIds.EXPENSE
                && transactionType != DBHelper.TransactionDbIds.REVENUE)
        {
            transactionType = DBHelper.TransactionDbIds.EXPENSE;
        }

        setupBudgetDropdown();
        setupAccountAutocomplete();
        setupDatePicker();

        if (isEditing)
        {
            toolbar.setTitle(R.string.editTransactionTitle);
            loadExistingTransaction();
        }
        else
        {
            toolbar.setTitle(R.string.newTransactionTitle);
            selectedDateMs = todayNoonMs();
            updateDateDisplay();

            String initialBudget = getIntent().getStringExtra(EXTRA_INITIAL_BUDGET);
            if (initialBudget != null && !initialBudget.isEmpty())
            {
                selectBudget(initialBudget);
            }
            else
            {
                selectBudget("");
            }
        }

        typeToggle.check(transactionType == DBHelper.TransactionDbIds.REVENUE
                ? R.id.btnTypeRevenue : R.id.btnTypeExpense);
        updateSaveButtonLabel();

        typeToggle.addOnButtonCheckedListener((group, checkedId, isChecked) ->
        {
            if (isChecked)
            {
                transactionType = checkedId == R.id.btnTypeRevenue
                        ? DBHelper.TransactionDbIds.REVENUE
                        : DBHelper.TransactionDbIds.EXPENSE;
                updateSaveButtonLabel();
            }
        });

        saveButton.setOnClickListener(v -> doSave());
    }

    private void setupBudgetDropdown()
    {
        budgetLabels.clear();
        budgetValues.clear();
        budgetLabels.add(getString(R.string.noBudgetOption));
        budgetValues.add("");

        List<String> names = db.getBudgetNames();
        for (String name : names)
        {
            budgetLabels.add(name);
            budgetValues.add(name);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_dropdown_item_1line,
                budgetLabels
        );
        budgetDropdown.setAdapter(adapter);
        budgetDropdown.setOnItemClickListener((parent, view, position, id) ->
        {
            if (position >= 0 && position < budgetValues.size())
            {
                selectedBudgetValue = budgetValues.get(position);
            }
        });
    }

    private void selectBudget(String budgetName)
    {
        selectedBudgetValue = budgetName != null ? budgetName : "";
        int index = budgetValues.indexOf(selectedBudgetValue);
        if (index >= 0)
        {
            budgetDropdown.setText(budgetLabels.get(index), false);
        }
        else if (!selectedBudgetValue.isEmpty())
        {
            // Keep historical budget name even if budget was later deleted
            budgetDropdown.setText(selectedBudgetValue, false);
        }
        else
        {
            budgetDropdown.setText(budgetLabels.get(0), false);
        }
    }

    private void setupAccountAutocomplete()
    {
        List<String> accounts = db.getDistinctAccounts();
        if (!accounts.isEmpty())
        {
            ArrayAdapter<String> adapter = new ArrayAdapter<>(
                    this,
                    android.R.layout.simple_dropdown_item_1line,
                    accounts
            );
            accountEdit.setAdapter(adapter);
        }
    }

    private void setupDatePicker()
    {
        dateEdit.setOnClickListener(v ->
        {
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                    .setTitleText(R.string.date)
                    .setSelection(CalendarUtil.localMsToUtcPickerMs(selectedDateMs))
                    .build();

            picker.addOnPositiveButtonClickListener(selection ->
            {
                if (selection != null)
                {
                    selectedDateMs = CalendarUtil.utcPickerMsToLocalStartOfDay(selection) + (12L * 60L * 60L * 1000L);
                    updateDateDisplay();
                }
            });

            picker.show(getSupportFragmentManager(), "tx_date_picker");
        });

        chipToday.setOnClickListener(v ->
        {
            selectedDateMs = todayNoonMs();
            updateDateDisplay();
        });

        chipYesterday.setOnClickListener(v ->
        {
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_YEAR, -1);
            selectedDateMs = CalendarUtil.getStartOfDayMs(
                    cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
            ) + (12L * 60L * 60L * 1000L);
            updateDateDisplay();
        });
    }

    private static long todayNoonMs()
    {
        Calendar cal = Calendar.getInstance();
        return CalendarUtil.getStartOfDayMs(
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
        ) + (12L * 60L * 60L * 1000L);
    }

    private void updateDateDisplay()
    {
        DateFormat df = DateFormat.getDateInstance(DateFormat.MEDIUM);
        dateEdit.setText(df.format(new Date(selectedDateMs)));

        Calendar selectedCal = Calendar.getInstance();
        selectedCal.setTimeInMillis(selectedDateMs);

        Calendar today = Calendar.getInstance();
        Calendar yesterday = Calendar.getInstance();
        yesterday.add(Calendar.DAY_OF_YEAR, -1);

        chipToday.setChecked(isSameDay(selectedCal, today));
        chipYesterday.setChecked(isSameDay(selectedCal, yesterday));
    }

    private static boolean isSameDay(Calendar a, Calendar b)
    {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private void loadExistingTransaction()
    {
        Transaction tx = db.getTransaction(transactionId);
        if (tx == null)
        {
            finish();
            return;
        }
        transactionType = tx.type;
        nameEdit.setText(tx.description);
        accountEdit.setText(tx.account);
        valueEdit.setText(String.format(Locale.US, "%.2f", tx.value));
        noteEdit.setText(tx.note);
        selectedDateMs = tx.dateMs;
        updateDateDisplay();
        selectBudget(tx.budget);
    }

    private void updateSaveButtonLabel()
    {
        if (isEditing)
        {
            saveButton.setText(R.string.updateTransaction);
        }
        else if (transactionType == DBHelper.TransactionDbIds.REVENUE)
        {
            saveButton.setText(R.string.saveRevenue);
        }
        else
        {
            saveButton.setText(R.string.saveExpense);
        }
    }

    private void doSave()
    {
        String valueStr = valueEdit.getText() != null ? valueEdit.getText().toString().trim() : "";
        if (valueStr.isEmpty())
        {
            Snackbar.make(saveButton, R.string.valueMissing, Snackbar.LENGTH_LONG).show();
            valueEdit.requestFocus();
            return;
        }

        double value;
        try
        {
            value = Double.parseDouble(valueStr);
        }
        catch (NumberFormatException e)
        {
            Snackbar.make(saveButton, R.string.valueInvalid, Snackbar.LENGTH_LONG).show();
            valueEdit.requestFocus();
            return;
        }

        if (value < 0)
        {
            Snackbar.make(saveButton, R.string.valueInvalid, Snackbar.LENGTH_LONG).show();
            valueEdit.requestFocus();
            return;
        }

        String name = nameEdit.getText() != null ? nameEdit.getText().toString().trim() : "";
        if (name.isEmpty())
        {
            nameInputLayout.setError(getString(R.string.merchantNameMissing));
            nameEdit.requestFocus();
            return;
        }
        nameInputLayout.setError(null);

        String account = accountEdit.getText() != null ? accountEdit.getText().toString().trim() : "";
        String note = noteEdit.getText() != null ? noteEdit.getText().toString().trim() : "";

        // Sync selectedBudgetValue in case text matches a budget label
        String budgetText = budgetDropdown.getText() != null ? budgetDropdown.getText().toString() : "";
        int labelIdx = budgetLabels.indexOf(budgetText);
        if (labelIdx >= 0)
        {
            selectedBudgetValue = budgetValues.get(labelIdx);
        }

        if (isEditing)
        {
            db.updateTransaction(transactionId, transactionType, name, account,
                    selectedBudgetValue, value, note, selectedDateMs, "");
        }
        else
        {
            db.insertTransaction(transactionType, name, account,
                    selectedBudgetValue, value, note, selectedDateMs, "");
        }

        finish();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu)
    {
        if (isEditing)
        {
            getMenuInflater().inflate(R.menu.transaction_editor_menu, menu);
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item)
    {
        if (item.getItemId() == R.id.action_delete && isEditing)
        {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.deleteTransactionTitle)
                    .setMessage(R.string.deleteTransactionConfirmation)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.delete, (dialog, which) ->
                    {
                        db.deleteTransaction(transactionId);
                        finish();
                    })
                    .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy()
    {
        if (db != null)
        {
            db.close();
            db = null;
        }
        super.onDestroy();
    }
}
