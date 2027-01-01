package protect.budgetwatch;

import android.content.Intent;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class TransactionViewActivityTest
{
    @Before
    public void setUp()
    {
        ShadowLog.stream = System.out;
    }

    @Test
    public void addExpenseSavesToDatabase()
    {
        Intent intent = new Intent();
        intent.putExtra(TransactionViewActivity.EXTRA_TYPE, DBHelper.TransactionDbIds.EXPENSE);

        ActivityController<TransactionViewActivity> controller =
                Robolectric.buildActivity(TransactionViewActivity.class, intent).create();
        TransactionViewActivity activity = controller.get();

        DBHelper db = new DBHelper(activity);
        db.insertBudget("Groceries", 500);
        db.close();

        controller.destroy();

        // Relaunch with budget present in dropdown
        controller = Robolectric.buildActivity(TransactionViewActivity.class, intent)
                .create().start().resume().visible();
        activity = controller.get();

        EditText valueEdit = activity.findViewById(R.id.valueEdit);
        EditText nameEdit = activity.findViewById(R.id.nameEdit);
        AutoCompleteTextView budgetDropdown = activity.findViewById(R.id.budgetDropdown);
        EditText accountEdit = activity.findViewById(R.id.accountEdit);
        EditText noteEdit = activity.findViewById(R.id.noteEdit);
        MaterialButton saveButton = activity.findViewById(R.id.btnSaveTransaction);

        valueEdit.setText("42.50");
        nameEdit.setText("Trader Joe's");
        budgetDropdown.setText("Groceries", false);
        accountEdit.setText("Chase Visa");
        noteEdit.setText("Weekly produce");

        assertFalse(activity.isFinishing());
        saveButton.performClick();
        assertTrue(activity.isFinishing());

        db = new DBHelper(activity);
        assertEquals(1, db.getTransactionCount(DBHelper.TransactionDbIds.EXPENSE));
        Transaction saved = db.getTransaction(1);
        assertNotNull(saved);
        assertEquals(DBHelper.TransactionDbIds.EXPENSE, saved.type);
        assertEquals("Trader Joe's", saved.description);
        assertEquals("Groceries", saved.budget);
        assertEquals("Chase Visa", saved.account);
        assertEquals("Weekly produce", saved.note);
        assertEquals(42.50, saved.value, 0.001);
        assertEquals("", saved.receipt);
        db.close();
    }

    @Test
    public void toggleToRevenueAndSave()
    {
        Intent intent = new Intent();
        intent.putExtra(TransactionViewActivity.EXTRA_TYPE, DBHelper.TransactionDbIds.EXPENSE);

        ActivityController<TransactionViewActivity> controller =
                Robolectric.buildActivity(TransactionViewActivity.class, intent)
                        .create().start().resume().visible();
        TransactionViewActivity activity = controller.get();

        MaterialButtonToggleGroup toggle = activity.findViewById(R.id.transactionTypeToggle);
        toggle.check(R.id.btnTypeRevenue);

        EditText valueEdit = activity.findViewById(R.id.valueEdit);
        EditText nameEdit = activity.findViewById(R.id.nameEdit);
        MaterialButton saveButton = activity.findViewById(R.id.btnSaveTransaction);

        assertEquals(activity.getString(R.string.saveRevenue), saveButton.getText().toString());

        valueEdit.setText("2450.00");
        nameEdit.setText("Paycheck");
        saveButton.performClick();
        assertTrue(activity.isFinishing());

        DBHelper db = new DBHelper(activity);
        assertEquals(1, db.getTransactionCount(DBHelper.TransactionDbIds.REVENUE));
        assertEquals(0, db.getTransactionCount(DBHelper.TransactionDbIds.EXPENSE));
        db.close();
    }

    @Test
    public void editExistingTransactionUpdatesDirectly()
    {
        MainActivity host = Robolectric.setupActivity(MainActivity.class);
        DBHelper db = new DBHelper(host);
        db.insertBudget("Dining Out", 200);
        db.insertTransaction(DBHelper.TransactionDbIds.EXPENSE, "Coffee", "Cash", "Dining Out",
                5.50, "latte", System.currentTimeMillis(), "");
        db.close();

        Intent editIntent = new Intent();
        editIntent.putExtra(TransactionViewActivity.EXTRA_TRANSACTION_ID, 1);
        editIntent.putExtra(TransactionViewActivity.EXTRA_TYPE, DBHelper.TransactionDbIds.EXPENSE);

        ActivityController<TransactionViewActivity> controller =
                Robolectric.buildActivity(TransactionViewActivity.class, editIntent)
                        .create().start().resume().visible();
        TransactionViewActivity activity = controller.get();

        EditText valueEdit = activity.findViewById(R.id.valueEdit);
        EditText nameEdit = activity.findViewById(R.id.nameEdit);
        MaterialButton saveButton = activity.findViewById(R.id.btnSaveTransaction);

        assertEquals("5.50", valueEdit.getText().toString());
        assertEquals("Coffee", nameEdit.getText().toString());

        valueEdit.setText("6.75");
        nameEdit.setText("Blue Bottle");
        saveButton.performClick();
        assertTrue(activity.isFinishing());

        db = new DBHelper(activity);
        Transaction updated = db.getTransaction(1);
        assertNotNull(updated);
        assertEquals("Blue Bottle", updated.description);
        assertEquals(6.75, updated.value, 0.001);
        db.close();
    }

    @Test
    public void emptyAmountDoesNotSave()
    {
        Intent intent = new Intent();
        intent.putExtra(TransactionViewActivity.EXTRA_TYPE, DBHelper.TransactionDbIds.EXPENSE);

        ActivityController<TransactionViewActivity> controller =
                Robolectric.buildActivity(TransactionViewActivity.class, intent)
                        .create().start().resume().visible();
        TransactionViewActivity activity = controller.get();

        MaterialButton saveButton = activity.findViewById(R.id.btnSaveTransaction);
        saveButton.performClick();

        assertFalse(activity.isFinishing());
        DBHelper db = new DBHelper(activity);
        assertEquals(0, db.getTransactionCount(DBHelper.TransactionDbIds.EXPENSE));
        db.close();
    }

    @Test
    public void emptyMerchantNameDoesNotSave()
    {
        Intent intent = new Intent();
        intent.putExtra(TransactionViewActivity.EXTRA_TYPE, DBHelper.TransactionDbIds.EXPENSE);

        ActivityController<TransactionViewActivity> controller =
                Robolectric.buildActivity(TransactionViewActivity.class, intent)
                        .create().start().resume().visible();
        TransactionViewActivity activity = controller.get();

        EditText valueEdit = activity.findViewById(R.id.valueEdit);
        valueEdit.setText("19.95");

        MaterialButton saveButton = activity.findViewById(R.id.btnSaveTransaction);
        saveButton.performClick();

        assertFalse(activity.isFinishing());
        com.google.android.material.textfield.TextInputLayout nameInputLayout =
                activity.findViewById(R.id.nameInputLayout);
        assertEquals(activity.getString(R.string.merchantNameMissing),
                nameInputLayout.getError().toString());

        DBHelper db = new DBHelper(activity);
        assertEquals(0, db.getTransactionCount(DBHelper.TransactionDbIds.EXPENSE));
        db.close();
    }
}
