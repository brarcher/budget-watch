package protect.budgetwatch;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Single-column Transactions tab with always-visible live search and type/budget/date filters.
 */
public class TransactionsFragment extends Fragment implements TransactionListAdapter.Listener
{
    interface Host
    {
        void setFabExtended(boolean extended);
    }

    private DBHelper db;
    private EditText searchEditText;
    private ImageButton btnClearSearch;
    private HorizontalScrollView filterChipsScrollView;
    private ChipGroup typeChipGroup;
    private Chip chipTypeAll;
    private Chip chipTypeExpense;
    private Chip chipTypeRevenue;
    private Chip chipActiveBudget;
    private Chip chipBudgetFilter;
    private Chip chipDateFilter;

    private RecyclerView recyclerView;
    private View emptyView;
    private TextView emptyTitle;
    private TextView emptyMessage;
    private TransactionListAdapter adapter;

    private static final String STATE_TYPE = "filter_type";
    private static final String STATE_BUDGET = "filter_budget";
    private static final String STATE_START_MS = "filter_start_ms";
    private static final String STATE_END_MS = "filter_end_ms";
    private static final String STATE_DATE_LABEL = "filter_date_label";
    private static final String STATE_SEARCH = "filter_search";

    private Integer selectedType = null; // null = All
    private String selectedBudget = null;
    private Long filterStartMs = null;
    private Long filterEndMs = null;
    private String filterDateLabel = null;
    private String searchQuery = "";

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null)
        {
            if (savedInstanceState.containsKey(STATE_TYPE))
            {
                selectedType = savedInstanceState.getInt(STATE_TYPE);
            }
            selectedBudget = savedInstanceState.getString(STATE_BUDGET);
            if (savedInstanceState.containsKey(STATE_START_MS) && savedInstanceState.containsKey(STATE_END_MS))
            {
                filterStartMs = savedInstanceState.getLong(STATE_START_MS);
                filterEndMs = savedInstanceState.getLong(STATE_END_MS);
                filterDateLabel = savedInstanceState.getString(STATE_DATE_LABEL);
            }
            searchQuery = savedInstanceState.getString(STATE_SEARCH, "");
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState)
    {
        super.onSaveInstanceState(outState);
        if (selectedType != null)
        {
            outState.putInt(STATE_TYPE, selectedType);
        }
        if (selectedBudget != null)
        {
            outState.putString(STATE_BUDGET, selectedBudget);
        }
        if (filterStartMs != null && filterEndMs != null)
        {
            outState.putLong(STATE_START_MS, filterStartMs);
            outState.putLong(STATE_END_MS, filterEndMs);
            outState.putString(STATE_DATE_LABEL, filterDateLabel);
        }
        outState.putString(STATE_SEARCH, searchQuery);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState)
    {
        View view = inflater.inflate(R.layout.fragment_transactions, container, false);
        db = new DBHelper(requireContext());

        searchEditText = view.findViewById(R.id.searchEditText);
        btnClearSearch = view.findViewById(R.id.btnClearSearch);
        filterChipsScrollView = view.findViewById(R.id.filterChipsScrollView);
        typeChipGroup = view.findViewById(R.id.typeChipGroup);
        chipTypeAll = view.findViewById(R.id.chipTypeAll);
        chipTypeExpense = view.findViewById(R.id.chipTypeExpense);
        chipTypeRevenue = view.findViewById(R.id.chipTypeRevenue);
        chipActiveBudget = view.findViewById(R.id.chipActiveBudget);
        chipBudgetFilter = view.findViewById(R.id.chipBudgetFilter);
        chipDateFilter = view.findViewById(R.id.chipDateFilter);

        recyclerView = view.findViewById(R.id.transactionsRecyclerView);
        emptyView = view.findViewById(R.id.emptyTransactionsView);
        emptyTitle = view.findViewById(R.id.emptyTransactionsTitle);
        emptyMessage = view.findViewById(R.id.emptyTransactionsMessage);

        adapter = new TransactionListAdapter(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);
        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener()
        {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy)
            {
                if (!(getActivity() instanceof Host))
                {
                    return;
                }
                if (dy > 12)
                {
                    ((Host) getActivity()).setFabExtended(false);
                }
                else if (dy < -12 || !rv.canScrollVertically(-1))
                {
                    ((Host) getActivity()).setFabExtended(true);
                }
            }
        });

        setupSearchAndFilters();
        if (!searchQuery.isEmpty())
        {
            searchEditText.setText(searchQuery);
            btnClearSearch.setVisibility(View.VISIBLE);
        }
        if (selectedType == null)
        {
            chipTypeAll.setChecked(true);
        }
        else if (selectedType == DBHelper.TransactionDbIds.EXPENSE)
        {
            chipTypeExpense.setChecked(true);
        }
        else if (selectedType == DBHelper.TransactionDbIds.REVENUE)
        {
            chipTypeRevenue.setChecked(true);
        }
        return view;
    }

    private void setupSearchAndFilters()
    {
        searchEditText.addTextChangedListener(new TextWatcher()
        {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after)
            {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count)
            {
                searchQuery = s != null ? s.toString() : "";
                btnClearSearch.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                refreshData();
            }

            @Override
            public void afterTextChanged(Editable s)
            {
            }
        });

        btnClearSearch.setOnClickListener(v -> searchEditText.setText(""));

        chipTypeAll.setOnClickListener(v ->
        {
            selectedType = null;
            refreshData();
        });
        chipTypeExpense.setOnClickListener(v ->
        {
            selectedType = DBHelper.TransactionDbIds.EXPENSE;
            refreshData();
        });
        chipTypeRevenue.setOnClickListener(v ->
        {
            selectedType = DBHelper.TransactionDbIds.REVENUE;
            refreshData();
        });

        chipActiveBudget.setOnClickListener(v -> showBudgetPickerDialog());
        chipActiveBudget.setOnCloseIconClickListener(v ->
        {
            selectedBudget = null;
            updateFilterChips();
            refreshData();
        });

        chipBudgetFilter.setOnClickListener(v -> showBudgetPickerDialog());

        chipDateFilter.setOnCloseIconClickListener(v ->
        {
            filterStartMs = null;
            filterEndMs = null;
            filterDateLabel = null;
            updateFilterChips();
            refreshData();
        });
    }

    void applyBudgetAndWindowFilter(@Nullable String budgetName, @Nullable TimeWindow window)
    {
        this.selectedBudget = budgetName;
        if (window != null)
        {
            this.filterStartMs = window.startMs;
            this.filterEndMs = window.endMs;
            this.filterDateLabel = window.getShortFilterLabel();
        }
        else
        {
            this.filterStartMs = null;
            this.filterEndMs = null;
            this.filterDateLabel = null;
        }
        if (isAdded())
        {
            updateFilterChips();
            scrollFiltersToStart();
            refreshData();
        }
    }

    private void scrollFiltersToStart()
    {
        if (filterChipsScrollView != null)
        {
            filterChipsScrollView.post(() -> filterChipsScrollView.scrollTo(0, 0));
        }
    }

    private void showBudgetPickerDialog()
    {
        List<String> budgetNames = db.getBudgetNames();
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.allBudgetsOption));
        labels.addAll(budgetNames);

        int checked = 0;
        if (selectedBudget != null)
        {
            int idx = budgetNames.indexOf(selectedBudget);
            if (idx >= 0)
            {
                checked = idx + 1;
            }
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.budget)
                .setSingleChoiceItems(labels.toArray(new String[0]), checked, (dialog, which) ->
                {
                    selectedBudget = which == 0 ? null : budgetNames.get(which - 1);
                    updateFilterChips();
                    if (selectedBudget != null)
                    {
                        scrollFiltersToStart();
                    }
                    refreshData();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void updateFilterChips()
    {
        if (selectedBudget != null)
        {
            chipActiveBudget.setVisibility(View.VISIBLE);
            chipActiveBudget.setText(selectedBudget);
            chipActiveBudget.setCloseIconVisible(true);
            chipActiveBudget.setCloseIconResource(R.drawable.ic_close);
            chipActiveBudget.setCloseIconTintResource(R.color.brand_on_primary);
            chipActiveBudget.setChipBackgroundColorResource(R.color.brand_primary);
            chipActiveBudget.setTextColor(requireContext().getColor(R.color.brand_on_primary));
            chipBudgetFilter.setVisibility(View.GONE);
        }
        else
        {
            chipActiveBudget.setVisibility(View.GONE);
            chipBudgetFilter.setVisibility(View.VISIBLE);
            chipBudgetFilter.setText(getString(R.string.budgetFilterChip) + " ▾");
            chipBudgetFilter.setCloseIconVisible(false);
            chipBudgetFilter.setChipBackgroundColorResource(R.color.card_surface);
            chipBudgetFilter.setTextColor(requireContext().getColor(R.color.text_primary));
        }

        if (filterStartMs != null && filterEndMs != null && filterDateLabel != null)
        {
            chipDateFilter.setVisibility(View.VISIBLE);
            chipDateFilter.setText(filterDateLabel);
            chipDateFilter.setCloseIconTintResource(R.color.brand_on_primary);
            chipDateFilter.setChipBackgroundColorResource(R.color.brand_primary);
            chipDateFilter.setTextColor(requireContext().getColor(R.color.brand_on_primary));
        }
        else
        {
            chipDateFilter.setVisibility(View.GONE);
        }
    }

    @Override
    public void onResume()
    {
        super.onResume();
        updateFilterChips();
        refreshData();
    }

    void refreshData()
    {
        if (db == null || getContext() == null)
        {
            return;
        }

        List<Transaction> transactions = db.getTransactionsUnified(
                selectedType,
                selectedBudget,
                searchQuery,
                filterStartMs,
                filterEndMs
        );

        if (transactions.isEmpty())
        {
            recyclerView.setVisibility(View.GONE);
            emptyView.setVisibility(View.VISIBLE);

            boolean hasFilters = (searchQuery != null && !searchQuery.trim().isEmpty())
                    || selectedBudget != null
                    || filterStartMs != null
                    || selectedType != null;
            emptyTitle.setText(R.string.noTransactionsTitle);
            emptyMessage.setText(hasFilters ? R.string.noMatchingTransactions : R.string.noTransactions);
        }
        else
        {
            recyclerView.setVisibility(View.VISIBLE);
            emptyView.setVisibility(View.GONE);
            adapter.submitTransactions(requireContext(), transactions);
        }
    }

    Integer getActiveTypeFilter()
    {
        return selectedType;
    }

    String getActiveBudgetFilter()
    {
        return selectedBudget;
    }

    @Override
    public void onTransactionClicked(Transaction transaction)
    {
        Intent intent = new Intent(requireContext(), TransactionViewActivity.class);
        intent.putExtra(TransactionViewActivity.EXTRA_TRANSACTION_ID, transaction.id);
        intent.putExtra(TransactionViewActivity.EXTRA_TYPE, transaction.type);
        startActivity(intent);
    }

    @Override
    public void onDestroyView()
    {
        if (db != null)
        {
            db.close();
            db = null;
        }
        super.onDestroyView();
    }
}
