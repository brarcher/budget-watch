package protect.budgetwatch;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedList;
import java.util.List;

/**
 * Helper class for managing data in the database
 */
class DBHelper extends SQLiteOpenHelper
{
    private static final String DATABASE_NAME = "BudgetWatch.db";

    public static final int ORIGINAL_DATABASE_VERSION = 1;
    public static final int DATABASE_VERSION = 2;

    /**
     * All strings used with the budget table
     */
    static class BudgetDbIds
    {
        public static final String TABLE = "budgets";
        public static final String NAME = "_id";
        public static final String MAX = "max";
    }

    /**
     * All strings used in the transaction table
     */
    static class TransactionDbIds
    {
        public static final String TABLE = "transactions";
        public static final String NAME = "_id";
        public static final String TYPE = "type";
        public static final String DESCRIPTION = "description";
        public static final String ACCOUNT = "account";
        public static final String BUDGET = "budget";
        public static final String VALUE = "value";
        public static final String NOTE = "note";
        public static final String DATE = "date";
        public static final String RECEIPT = "receipt";

        public static final int EXPENSE = 1;
        public static final int REVENUE = 2;
    }

    private final Context _context;

    public DBHelper(Context context)
    {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
        _context = context;
    }

    /**
     * Send a notification that the transaction database has changed
     */
    private void sendChangeNotification()
    {
        Intent intent = new Intent(TransactionDatabaseChangedReceiver.ACTION_DATABASE_CHANGED);
        intent.setPackage(_context.getPackageName());
        _context.sendBroadcast(intent);
    }

    @Override
    public void onCreate(SQLiteDatabase db)
    {
        // create table for budgets
        db.execSQL(
                "create table  " + BudgetDbIds.TABLE + "(" +
                        BudgetDbIds.NAME + " text primary key," +
                        BudgetDbIds.MAX + " INTEGER not null)");
       // create table for transactions
        db.execSQL("create table " + TransactionDbIds.TABLE + "(" +
                TransactionDbIds.NAME + " INTEGER primary key autoincrement," +
                TransactionDbIds.TYPE + " INTEGER not null," +
                TransactionDbIds.DESCRIPTION + " TEXT not null," +
                TransactionDbIds.ACCOUNT + " TEXT," +
                TransactionDbIds.BUDGET + " TEXT," +
                TransactionDbIds.VALUE + " REAL not null," +
                TransactionDbIds.NOTE + " TEXT," +
                TransactionDbIds.DATE + " INTEGER not null," +
                TransactionDbIds.RECEIPT + " TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion)
    {
        // Upgrade from version 1 to version 2
        if(oldVersion < 2 && newVersion >= 2)
        {
            db.execSQL("ALTER TABLE " + TransactionDbIds.TABLE
                + " ADD COLUMN " + TransactionDbIds.RECEIPT + " TEXT");
        }
    }

    /**
     * Insert a budget into the database.
     *
     * @param name
     *      name of the budget
     * @param max
     *      the value of the budget, per month
     * @return true if the insertion was successful,
     * false otherwise
     */
    public boolean insertBudget(final String name, final int max)
    {
        SQLiteDatabase db = getWritableDatabase();
        boolean result = insertBudget(db, name, max);
        db.close();

        return result;
    }

    /**
     * Insert a budget into the database, using a provided
     * writable database instance. This is useful if
     * multiple insertions will occur in the same transaction.
     *
     * @param writableDb
     *      writable database instance to use
     * @param name
     *      name of the budget
     * @param max
     *      the value of the budget, per month
     * @return true if the insertion was successful,
     * false otherwise
     */
    public boolean insertBudget(SQLiteDatabase writableDb, final String name, final int max)
    {
        ContentValues contentValues = new ContentValues();
        contentValues.put(BudgetDbIds.NAME, name);
        contentValues.put(BudgetDbIds.MAX, max);

        final long newId = writableDb.insert(BudgetDbIds.TABLE, null, contentValues);
        return (newId != -1);
    }

    /**
     * Update the budget value of a given budget in the database
     *
     * @param name
     *      name of the budget to update
     * @param max
     *      updated budget value to commit
     * @return true if the provided budget exists and the value
     * was successfully updated, false otherwise.
     */
    public boolean updateBudget(final String name, final int max)
    {
        ContentValues contentValues = new ContentValues();
        contentValues.put(BudgetDbIds.MAX, max);

        SQLiteDatabase db = getWritableDatabase();
        int rowsUpdated = db.update(BudgetDbIds.TABLE, contentValues, BudgetDbIds.NAME + "=?",
                new String[]{name});
        db.close();

        return (rowsUpdated == 1);
    }

    /**
     * Delete a given budget from the database
     *
     * @param name
     *      name of the budget to delete
     * @return if the budget was successfully deleted,
     * false otherwise
     */
    public boolean deleteBudget (final String name)
    {
        SQLiteDatabase db = getWritableDatabase();
        int rowsDeleted =  db.delete(BudgetDbIds.TABLE,
                BudgetDbIds.NAME + " = ? ",
                new String[]{name});
        db.close();
        return (rowsDeleted == 1);
    }

    /**
     * Get Budget object for the named budget in the database,
     * but only fill in the 'name' and 'max' fields;
     * the value of other fields is undefined.
     *
     * @param name
     *      name of the budget to query
     * @return Budget object representing the named budget,
     * or null if it could not be queried
     */
    public Budget getBudgetStoredOnly(final String name)
    {
        SQLiteDatabase db = getReadableDatabase();
        Cursor data = db.rawQuery("select * from " + BudgetDbIds.TABLE +
                " where " + BudgetDbIds.NAME + "=?", new String[]{name});

        Budget budget = null;

        if(data.getCount() == 1)
        {
            data.moveToFirst();
            String goalName = data.getString(data.getColumnIndexOrThrow(BudgetDbIds.NAME));
            int goalMax = data.getInt(data.getColumnIndexOrThrow(BudgetDbIds.MAX));

            budget = new Budget(goalName, goalMax, 0);
        }

        data.close();
        db.close();

        return budget;
    }

    /**
     * Rename a budget and update all matching transactions atomically.
     */
    public boolean renameBudget(final String oldName, final String newName, final int newMax)
    {
        if (oldName.equals(newName))
        {
            return updateBudget(oldName, newMax);
        }

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try
        {
            ContentValues budgetValues = new ContentValues();
            budgetValues.put(BudgetDbIds.NAME, newName);
            budgetValues.put(BudgetDbIds.MAX, newMax);

            int updated = db.update(BudgetDbIds.TABLE, budgetValues,
                    BudgetDbIds.NAME + "=?", new String[]{oldName});
            if (updated != 1)
            {
                return false;
            }

            ContentValues txValues = new ContentValues();
            txValues.put(TransactionDbIds.BUDGET, newName);
            db.update(TransactionDbIds.TABLE, txValues,
                    TransactionDbIds.BUDGET + "=?", new String[]{oldName});

            db.setTransactionSuccessful();
            sendChangeNotification();
            return true;
        }
        catch (Exception e)
        {
            return false;
        }
        finally
        {
            db.endTransaction();
            db.close();
        }
    }

    /**
     * Get Budget objects for each budget in the database,
     * with the 'current' field filled out from all transactions
     * between the provided dates.
     *
     * @param startDateMs
     *      first date in milliseconds for transactions to compute
     *      into the 'current' field.
     * @param endDateMs
     *      last date in milliseconds for transactions to compute
     *      into the 'current' field.
     * @return list of Budget objects, or an empty field if none
     * could be found.
     */
    public List<Budget> getBudgets(long startDateMs, long endDateMs)
    {
        Calendar date = Calendar.getInstance();
        date.setTimeInMillis(startDateMs);
        final int MONTHS_PER_YEAR = 12;
        int startMonths = date.get(Calendar.YEAR) * MONTHS_PER_YEAR + date.get(Calendar.MONTH);
        date.setTimeInMillis(endDateMs);
        int endMonths = date.get(Calendar.YEAR) * MONTHS_PER_YEAR + date.get(Calendar.MONTH);
        int totalMonthsInRange = endMonths - startMonths + 1;

        return getBudgetsForRange(startDateMs, endDateMs, totalMonthsInRange);
    }

    /**
     * Get Budget objects for each budget in the database, scaling each monthly budget max
     * by an explicit month multiplier (e.g., 12 for full-year or YTD view).
     */
    public List<Budget> getBudgetsForRange(long startDateMs, long endDateMs, int budgetMonthMultiplier)
    {
        SQLiteDatabase db = getReadableDatabase();

        final String TOTAL_EXPENSE_COL = "total_expense";
        final String TOTAL_REVENUE_COL = "total_revenue";

        final String BUDGET_ID = BudgetDbIds.TABLE + "." + BudgetDbIds.NAME;
        final String BUDGET_MAX = BudgetDbIds.TABLE + "." + BudgetDbIds.MAX;
        final String TRANS_VALUE = TransactionDbIds.TABLE + "." + TransactionDbIds.VALUE;
        final String TRANS_TYPE = TransactionDbIds.TABLE + "." + TransactionDbIds.TYPE;
        final String TRANS_DATE = TransactionDbIds.TABLE + "." + TransactionDbIds.DATE;
        final String TRANS_BUDGET = TransactionDbIds.TABLE + "." + TransactionDbIds.BUDGET;

        Cursor data = db.rawQuery("select " + BUDGET_ID + ", " + BUDGET_MAX + ", " +
                "(select total(" + TRANS_VALUE + ") from " + TransactionDbIds.TABLE + " where " +
                    BUDGET_ID + " = " + TRANS_BUDGET + " and " +
                    TRANS_TYPE + " = ? and " +
                    TRANS_DATE + " >= ? and " +
                    TRANS_DATE + " <= ?) " +
                    "as " + TOTAL_EXPENSE_COL + ", " +
                "(select total(" + TRANS_VALUE + ") from " + TransactionDbIds.TABLE + " where " +
                    BUDGET_ID + " = " + TRANS_BUDGET + " and " +
                    TRANS_TYPE + " = ? and " +
                    TRANS_DATE + " >= ? and " +
                    TRANS_DATE + " <= ?) " +
                    "as " + TOTAL_REVENUE_COL + " " +
                "from " + BudgetDbIds.TABLE + " order by " + BUDGET_ID,
                new String[]
                    {
                        Integer.toString(TransactionDbIds.EXPENSE),
                        Long.toString(startDateMs),
                        Long.toString(endDateMs),
                        Integer.toString(TransactionDbIds.REVENUE),
                        Long.toString(startDateMs),
                        Long.toString(endDateMs)
                    });

        LinkedList<Budget> budgets = new LinkedList<>();
        int multiplier = Math.max(1, budgetMonthMultiplier);

        if(data.moveToFirst())
        {
            do
            {
                String name = data.getString(data.getColumnIndexOrThrow(BudgetDbIds.NAME));
                int max = data.getInt(data.getColumnIndexOrThrow(BudgetDbIds.MAX)) * multiplier;
                double expenses = data.getDouble(data.getColumnIndexOrThrow(TOTAL_EXPENSE_COL));
                double revenues = data.getDouble(data.getColumnIndexOrThrow(TOTAL_REVENUE_COL));
                double current = expenses - revenues;
                int currentRounded = (int)Math.ceil(current);

                budgets.add(new Budget(name, max, currentRounded));
            } while(data.moveToNext());
        }

        data.close();
        db.close();

        return budgets;
    }

    /**
     * Get Budget object representing transactions which
     * have no budget, e.g. the budget is blank. The 'current' field
     * will be filled out from all transactions between the provided
     * dates, and the 'max' field is left at 0.
     *
     * @param startDateMs
     *      first date in milliseconds for transactions to compute
     *      into the 'current' field.
     * @param endDateMs
     *      last date in milliseconds for transactions to compute
     *      into the 'current' field.
     * @return Budget object
     */
    public Budget getBlankBudget(long startDateMs, long endDateMs)
    {
        SQLiteDatabase db = getReadableDatabase();

        final String TOTAL_EXPENSE_COL = "total_expense";
        final String TOTAL_REVENUE_COL = "total_revenue";

        final String TRANS_VALUE = TransactionDbIds.TABLE + "." + TransactionDbIds.VALUE;
        final String TRANS_TYPE = TransactionDbIds.TABLE + "." + TransactionDbIds.TYPE;
        final String TRANS_DATE = TransactionDbIds.TABLE + "." + TransactionDbIds.DATE;
        final String TRANS_BUDGET = TransactionDbIds.TABLE + "." + TransactionDbIds.BUDGET;

        Cursor data = db.rawQuery("select " +
                        "(select total(" + TRANS_VALUE + ") from " + TransactionDbIds.TABLE + " where " +
                        TRANS_BUDGET + " = '' and " +
                        TRANS_TYPE + " = ? and " +
                        TRANS_DATE + " >= ? and " +
                        TRANS_DATE + " <= ?) " +
                        "as " + TOTAL_EXPENSE_COL + ", " +
                        "(select total(" + TRANS_VALUE + ") from " + TransactionDbIds.TABLE + " where " +
                        TRANS_BUDGET + " = '' and " +
                        TRANS_TYPE + " = ? and " +
                        TRANS_DATE + " >= ? and " +
                        TRANS_DATE + " <= ?) " +
                        "as " + TOTAL_REVENUE_COL,
                new String[]
                        {
                                Integer.toString(TransactionDbIds.EXPENSE),
                                Long.toString(startDateMs),
                                Long.toString(endDateMs),
                                Integer.toString(TransactionDbIds.REVENUE),
                                Long.toString(startDateMs),
                                Long.toString(endDateMs)
                        });

        int total = 0;

        if(data.moveToFirst())
        {
            int expenses = data.getInt(data.getColumnIndexOrThrow(TOTAL_EXPENSE_COL));
            int revenues = data.getInt(data.getColumnIndexOrThrow(TOTAL_REVENUE_COL));
            total = expenses - revenues;
        }

        data.close();
        db.close();

        return new Budget("", 0, total);
    }

    /**
     * @return list of all budget names in the database
     */
    public List<String> getBudgetNames()
    {
        SQLiteDatabase db = getReadableDatabase();
        Cursor data = db.rawQuery("select " + BudgetDbIds.NAME + " from " + BudgetDbIds.TABLE +
                " ORDER BY " + BudgetDbIds.NAME, null);

        LinkedList<String> budgetNames = new LinkedList<>();

        if(data.moveToFirst())
        {
            do
            {
                String name = data.getString(data.getColumnIndexOrThrow(BudgetDbIds.NAME));

                budgetNames.add(name);
            } while(data.moveToNext());
        }

        data.close();
        db.close();

        return budgetNames;
    }

    /**
     * @return the number of budgets in the database
     */
    public int getBudgetCount()
    {
        SQLiteDatabase db = getReadableDatabase();
        Cursor data =  db.rawQuery("SELECT Count(*) FROM " + BudgetDbIds.TABLE, null);

        int numItems = 0;

        if(data.getCount() == 1)
        {
            data.moveToFirst();
            numItems = data.getInt(0);
        }

        data.close();
        db.close();

        return numItems;
    }

    /**
     * Insert a transaction into the database.
     *
     * @return true if the insertion was successful,
     * false otherwise
     */
    public boolean insertTransaction(final int type, final String description, final String account, final String budget,
                                 final double value, final String note, final long dateInMs, final String receipt)
    {
        ContentValues contentValues = new ContentValues();
        contentValues.put(TransactionDbIds.TYPE, type);
        contentValues.put(TransactionDbIds.DESCRIPTION, description);
        contentValues.put(TransactionDbIds.ACCOUNT, account);
        contentValues.put(TransactionDbIds.BUDGET, budget);
        contentValues.put(TransactionDbIds.VALUE, value);
        contentValues.put(TransactionDbIds.NOTE, note);
        contentValues.put(TransactionDbIds.DATE, dateInMs);
        contentValues.put(TransactionDbIds.RECEIPT, receipt);

        SQLiteDatabase db = getWritableDatabase();
        long newId = db.insert(TransactionDbIds.TABLE, null, contentValues);
        db.close();

        if(newId != -1)
        {
            sendChangeNotification();
        }

        return (newId != -1);
    }

    /**
     * Insert a transaction into the database, using a provided
     * writable database instance. This is useful if
     * multiple insertions will occur in the same transaction.
     *
     * @param writableDb
     *      writable database instance to use
     * @return true if the insertion was successful,
     * false otherwise
     */
    public boolean insertTransaction(SQLiteDatabase writableDb, final int id, final int type, final String description, final String account, final String budget,
                                     final double value, final String note, final long dateInMs, final String receipt)
    {
        ContentValues contentValues = new ContentValues();
        contentValues.put(TransactionDbIds.NAME, id);
        contentValues.put(TransactionDbIds.TYPE, type);
        contentValues.put(TransactionDbIds.DESCRIPTION, description);
        contentValues.put(TransactionDbIds.ACCOUNT, account);
        contentValues.put(TransactionDbIds.BUDGET, budget);
        contentValues.put(TransactionDbIds.VALUE, value);
        contentValues.put(TransactionDbIds.NOTE, note);
        contentValues.put(TransactionDbIds.DATE, dateInMs);
        contentValues.put(TransactionDbIds.RECEIPT, receipt);

        long newId = writableDb.insert(TransactionDbIds.TABLE, null, contentValues);

        if(newId != -1)
        {
            sendChangeNotification();
        }

        return (newId != -1);
    }

    /**
     * Update the transaction in the database. The unique ID for
     * the transaction must be provided, all other fields represent
     * the values as will be updated in the database.
     *
     * @param id
     *      unique id for the transaction
     * @return true if the provided transaction exists and the value
     * was successfully updated, false otherwise.
     */
    public boolean updateTransaction(final int id, final int type, final String description,
                                     final String account, final String budget, final double value,
                                     final String note, final long dateInMs, final String receipt)
    {
        ContentValues contentValues = new ContentValues();
        contentValues.put(TransactionDbIds.TYPE, type);
        contentValues.put(TransactionDbIds.DESCRIPTION, description);
        contentValues.put(TransactionDbIds.ACCOUNT, account);
        contentValues.put(TransactionDbIds.BUDGET, budget);
        contentValues.put(TransactionDbIds.VALUE, value);
        contentValues.put(TransactionDbIds.NOTE, note);
        contentValues.put(TransactionDbIds.DATE, dateInMs);
        contentValues.put(TransactionDbIds.RECEIPT, receipt);

        SQLiteDatabase db = getWritableDatabase();
        int rowsUpdated = db.update(TransactionDbIds.TABLE, contentValues,
                TransactionDbIds.NAME + "=?",
                new String[]{Integer.toString(id)});
        db.close();

        if(rowsUpdated == 1)
        {
            sendChangeNotification();
        }

        return (rowsUpdated == 1);
    }

    /**
     * Get Transaction object for the named transaction in the database,
     *
     * @param id
     *      id of the transaction to query
     * @return Transaction object representing the named transaction,
     * or null if it could not be queried
     */
    public Transaction getTransaction(final int id)
    {
        SQLiteDatabase db = getReadableDatabase();
        Cursor data = db.rawQuery("select * from " + TransactionDbIds.TABLE +
                " where " + TransactionDbIds.NAME + "=?", new String[]{Integer.toString(id)});

        Transaction transaction = null;

        if(data.getCount() == 1)
        {
            data.moveToFirst();
            transaction = Transaction.toTransaction(data);
        }

        data.close();
        db.close();

        return transaction;
    }

    /**
     * Returns the number of transactions in the database
     * of the provided type.
     *
     * @param type
     *      transaction type to query, either EXPENSE or
     *      REVENUE
     * @return the number of transactions in the database
     * of the given type
     */
    public int getTransactionCount(final int type)
    {
        SQLiteDatabase db = getReadableDatabase();
        Cursor data =  db.rawQuery("SELECT Count(*) FROM " + TransactionDbIds.TABLE +
                " where " + TransactionDbIds.TYPE + "=?", new String[]{Integer.toString(type)});

        int numItems = 0;

        if(data.getCount() == 1)
        {
            data.moveToFirst();
            numItems = data.getInt(0);
        }

        data.close();
        db.close();

        return numItems;
    }

    /**
     * Delete a given transaction from the database
     *
     * @param id
     *      id of the transaction to delete
     * @return if the transaction was successfully deleted,
     * false otherwise
     */
    public boolean deleteTransaction(final int id)
    {
        SQLiteDatabase db = getWritableDatabase();
        int rowsDeleted =  db.delete(TransactionDbIds.TABLE,
                TransactionDbIds.NAME + " = ? ",
                new String[]{Integer.toString(id)});
        db.close();

        if(rowsDeleted == 1)
        {
            sendChangeNotification();
        }

        return (rowsDeleted == 1);
    }

    /**
     * Returns a cursor pointing to all transaction which are
     * either expenses or revenues (depends on type) from the
     * provided budget (if not null) and meet the query (if not null).
     *
     * @param type
     *      the type of transaction to query
     * @param budget
     *      if not null, all returned expenses will be from this budget.
     * @param search
     *      if not null, all returned expenses will have at least one field
     *      which contains this query string
     */
    public Cursor getTransactions(int type, String budget, String search, Long startDateMs, Long endDateMs)
    {
        SQLiteDatabase db = getReadableDatabase();

        LinkedList<String> args = new LinkedList<>();

        String query = "select * from " + TransactionDbIds.TABLE + " where " +
                TransactionDbIds.TYPE + "=" + type;

        if(budget != null)
        {
            query += " AND " + TransactionDbIds.BUDGET + "=?";
            args.addLast(budget);
        }

        if(search != null)
        {
            query += " AND ( ";

            String [] items = new String[]{TransactionDbIds.DESCRIPTION, TransactionDbIds.ACCOUNT,
                    TransactionDbIds.VALUE, TransactionDbIds.NOTE};

            for(int index = 0; index < items.length; index++)
            {
                query += "( " + items[index] + " LIKE ? )";
                if(index < (items.length-1))
                {
                    query += " OR ";
                }
                args.addLast("%" + search + "%");
            }

            query += " )";
        }

        if(startDateMs != null && endDateMs != null)
        {
            query += " AND " + TransactionDbIds.DATE + " >= ? AND " +
                    TransactionDbIds.DATE + " <= ?";
            args.addLast(Long.toString(startDateMs));
            args.addLast(Long.toString(endDateMs));
        }

        query += " ORDER BY " + TransactionDbIds.DATE + " DESC";

        String [] argArray = args.toArray(new String[args.size()]);

        Cursor res =  db.rawQuery(query, argArray);
        return res;
    }

    /**
     * @return Cursor pointing to all expense transactions
     * in the database
     */
    public Cursor getExpenses()
    {
        return getTransactions(TransactionDbIds.EXPENSE, null, null, null, null);
    }

    /**
     * @return Cursor pointing to all revenue transactions
     * in the database
     */
    public Cursor getRevenues()
    {
        return getTransactions(TransactionDbIds.REVENUE, null, null, null, null);
    }

    /**
     * Returns a Cursor pointing to all transactions in the database
     * with a receipt. If the provided endDate is not null, further
     * restricts returned transactions to have occurred on or before
     * the given date.
     *
     * @param endDate
     *      date to limit transactions by; if not null will only
     *      returns transactions on or before the given date.
     * @return Cursor pointing to transactions with receipts.
     */
    public Cursor getTransactionsWithReceipts(Long endDate)
    {
        List<String> argList = new ArrayList<>();
        if(endDate != null)
        {
            argList.add(endDate.toString());
        }
        String [] args = argList.toArray(new String[argList.size()]);

        SQLiteDatabase db = getReadableDatabase();
        Cursor res =  db.rawQuery("select * from " + TransactionDbIds.TABLE + " where " +
                " LENGTH(" + TransactionDbIds.RECEIPT + ") > 0 " +
                (endDate != null ? " AND " + TransactionDbIds.DATE + "<=? " : ""),
                args);
        return res;
    }

    /**
     * Summary totals for a given time period.
     */
    static class PeriodTotals
    {
        final double totalExpenses;
        final double totalRevenues;
        final double unbudgetedExpenses;

        PeriodTotals(double totalExpenses, double totalRevenues, double unbudgetedExpenses)
        {
            this.totalExpenses = totalExpenses;
            this.totalRevenues = totalRevenues;
            this.unbudgetedExpenses = unbudgetedExpenses;
        }
    }

    /**
     * Computes total expenses, total revenues, and unbudgeted expenses for a date range.
     */
    public PeriodTotals getPeriodTotals(long startDateMs, long endDateMs)
    {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " +
                "(SELECT TOTAL(" + TransactionDbIds.VALUE + ") FROM " + TransactionDbIds.TABLE +
                    " WHERE " + TransactionDbIds.TYPE + "=? AND " +
                    TransactionDbIds.DATE + ">=? AND " + TransactionDbIds.DATE + "<=?), " +
                "(SELECT TOTAL(" + TransactionDbIds.VALUE + ") FROM " + TransactionDbIds.TABLE +
                    " WHERE " + TransactionDbIds.TYPE + "=? AND " +
                    TransactionDbIds.DATE + ">=? AND " + TransactionDbIds.DATE + "<=?), " +
                "(SELECT TOTAL(" + TransactionDbIds.VALUE + ") FROM " + TransactionDbIds.TABLE +
                    " WHERE " + TransactionDbIds.TYPE + "=? AND (" +
                    TransactionDbIds.BUDGET + " IS NULL OR " + TransactionDbIds.BUDGET + "='') AND " +
                    TransactionDbIds.DATE + ">=? AND " + TransactionDbIds.DATE + "<=?)",
                new String[]{
                        Integer.toString(TransactionDbIds.EXPENSE),
                        Long.toString(startDateMs),
                        Long.toString(endDateMs),
                        Integer.toString(TransactionDbIds.REVENUE),
                        Long.toString(startDateMs),
                        Long.toString(endDateMs),
                        Integer.toString(TransactionDbIds.EXPENSE),
                        Long.toString(startDateMs),
                        Long.toString(endDateMs)
                }
        );

        double totalExpenses = 0;
        double totalRevenues = 0;
        double unbudgetedExpenses = 0;
        if (cursor.moveToFirst())
        {
            totalExpenses = cursor.getDouble(0);
            totalRevenues = cursor.getDouble(1);
            unbudgetedExpenses = cursor.getDouble(2);
        }
        cursor.close();
        db.close();
        return new PeriodTotals(totalExpenses, totalRevenues, unbudgetedExpenses);
    }

    /**
     * Queries transactions matching optional type, budget, live search (including budget name),
     * and optional date window, ordered newest-first.
     */
    public List<Transaction> getTransactionsUnified(Integer typeOrNull, String budgetOrNull,
                                                    String searchOrNull, Long startDateMs, Long endDateMs)
    {
        SQLiteDatabase db = getReadableDatabase();
        LinkedList<String> args = new LinkedList<>();
        StringBuilder query = new StringBuilder("SELECT * FROM " + TransactionDbIds.TABLE + " WHERE 1=1");

        if (typeOrNull != null)
        {
            query.append(" AND ").append(TransactionDbIds.TYPE).append("=?");
            args.addLast(Integer.toString(typeOrNull));
        }

        if (budgetOrNull != null)
        {
            query.append(" AND ").append(TransactionDbIds.BUDGET).append("=?");
            args.addLast(budgetOrNull);
        }

        if (searchOrNull != null && !searchOrNull.trim().isEmpty())
        {
            String pattern = "%" + searchOrNull.trim() + "%";
            String[] columns = new String[]{
                    TransactionDbIds.DESCRIPTION,
                    TransactionDbIds.BUDGET,
                    TransactionDbIds.ACCOUNT,
                    TransactionDbIds.VALUE,
                    TransactionDbIds.NOTE
            };
            query.append(" AND (");
            for (int i = 0; i < columns.length; i++)
            {
                if (i > 0)
                {
                    query.append(" OR ");
                }
                query.append(columns[i]).append(" LIKE ?");
                args.addLast(pattern);
            }
            query.append(")");
        }

        if (startDateMs != null && endDateMs != null)
        {
            query.append(" AND ").append(TransactionDbIds.DATE).append(">=?")
                 .append(" AND ").append(TransactionDbIds.DATE).append("<=?");
            args.addLast(Long.toString(startDateMs));
            args.addLast(Long.toString(endDateMs));
        }

        query.append(" ORDER BY ").append(TransactionDbIds.DATE).append(" DESC, ")
             .append(TransactionDbIds.NAME).append(" DESC");

        Cursor cursor = db.rawQuery(query.toString(), args.toArray(new String[0]));
        List<Transaction> results = new ArrayList<>(cursor.getCount());
        while (cursor.moveToNext())
        {
            results.add(Transaction.toTransaction(cursor));
        }
        cursor.close();
        db.close();
        return results;
    }

    /**
     * Returns distinct non-empty account names for autocomplete suggestions.
     */
    public List<String> getDistinctAccounts()
    {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT DISTINCT " + TransactionDbIds.ACCOUNT + " FROM " + TransactionDbIds.TABLE +
                        " WHERE " + TransactionDbIds.ACCOUNT + " IS NOT NULL AND TRIM(" +
                        TransactionDbIds.ACCOUNT + ") != '' ORDER BY " + TransactionDbIds.ACCOUNT + " COLLATE NOCASE",
                null
        );
        List<String> accounts = new ArrayList<>();
        while (cursor.moveToNext())
        {
            accounts.add(cursor.getString(0));
        }
        cursor.close();
        db.close();
        return accounts;
    }

    /**
     * Returns descending list of years spanning existing transactions (always including current year).
     */
    public List<Integer> getAvailableYears()
    {
        int currentYear = Calendar.getInstance().get(Calendar.YEAR);
        int minYear = currentYear;
        int maxYear = currentYear;

        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT MIN(" + TransactionDbIds.DATE + "), MAX(" + TransactionDbIds.DATE + ") FROM " + TransactionDbIds.TABLE,
                null
        );
        if (cursor.moveToFirst() && !cursor.isNull(0) && !cursor.isNull(1))
        {
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(cursor.getLong(0));
            minYear = Math.min(minYear, cal.get(Calendar.YEAR));
            cal.setTimeInMillis(cursor.getLong(1));
            maxYear = Math.max(maxYear, cal.get(Calendar.YEAR));
        }
        cursor.close();
        db.close();

        // Offer at least the last 3 years even on a fresh database
        minYear = Math.min(minYear, currentYear - 2);

        List<Integer> years = new ArrayList<>();
        for (int y = maxYear; y >= minYear; y--)
        {
            years.add(y);
        }
        return years;
    }
}
