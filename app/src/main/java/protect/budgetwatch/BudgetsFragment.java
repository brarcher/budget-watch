package protect.budgetwatch;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.util.Pair;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Calendar;
import java.util.List;

/**
 * Primary Budgets tab showing configurable time windows (Month, Last Month, YTD, Year, Custom),
 * a hero spending summary card, and a single-column list of budget cards.
 */
public class BudgetsFragment extends Fragment implements BudgetListAdapter.Listener
{
    interface Host
    {
        void openTransactionsForBudget(String budgetName, TimeWindow window);
        void setFabExtended(boolean extended);
    }

    private DBHelper db;
    private TimeWindow activeWindow;
    private int selectedYear;
    private boolean updatingChips = false;

    private Chip chipThisMonth;
    private Chip chipLastMonth;
    private Chip chipYtd;
    private Chip chipYear;
    private Chip chipCustom;
    private ImageButton btnPrevPeriod;
    private ImageButton btnNextPeriod;
    private TextView periodLabel;

    private TextView summaryTitle;
    private TextView summarySpent;
    private TextView summaryBudgetTotal;
    private TextView summaryRemainingBadge;
    private LinearProgressIndicator summaryProgress;
    private TextView summaryPercent;
    private TextView summaryExpenses;
    private TextView summaryRevenue;

    private RecyclerView budgetsRecyclerView;
    private View emptyBudgetsCard;
    private BudgetListAdapter adapter;

    private static final String STATE_SELECTED_YEAR = "selected_year";

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        selectedYear = Calendar.getInstance().get(Calendar.YEAR);
        if (savedInstanceState != null)
        {
            selectedYear = savedInstanceState.getInt(STATE_SELECTED_YEAR, selectedYear);
            activeWindow = TimeWindow.fromBundle(savedInstanceState);
        }
        if (activeWindow == null)
        {
            String defaultWindow = AppPreferences.getDefaultTimeWindow(requireContext());
            if (AppPreferences.WINDOW_YTD.equals(defaultWindow))
            {
                activeWindow = TimeWindow.yearToDate();
            }
            else
            {
                activeWindow = TimeWindow.thisMonth();
            }
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState)
    {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SELECTED_YEAR, selectedYear);
        if (activeWindow != null)
        {
            activeWindow.writeToBundle(outState);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState)
    {
        View view = inflater.inflate(R.layout.fragment_budgets, container, false);
        db = new DBHelper(requireContext());

        chipThisMonth = view.findViewById(R.id.chipThisMonth);
        chipLastMonth = view.findViewById(R.id.chipLastMonth);
        chipYtd = view.findViewById(R.id.chipYtd);
        chipYear = view.findViewById(R.id.chipYear);
        chipCustom = view.findViewById(R.id.chipCustom);
        btnPrevPeriod = view.findViewById(R.id.btnPrevPeriod);
        btnNextPeriod = view.findViewById(R.id.btnNextPeriod);
        periodLabel = view.findViewById(R.id.periodLabel);

        summaryTitle = view.findViewById(R.id.summaryTitle);
        summarySpent = view.findViewById(R.id.summarySpent);
        summaryBudgetTotal = view.findViewById(R.id.summaryBudgetTotal);
        summaryRemainingBadge = view.findViewById(R.id.summaryRemainingBadge);
        summaryProgress = view.findViewById(R.id.summaryProgress);
        summaryPercent = view.findViewById(R.id.summaryPercent);
        summaryExpenses = view.findViewById(R.id.summaryExpenses);
        summaryRevenue = view.findViewById(R.id.summaryRevenue);

        budgetsRecyclerView = view.findViewById(R.id.budgetsRecyclerView);
        emptyBudgetsCard = view.findViewById(R.id.emptyBudgetsCard);

        adapter = new BudgetListAdapter(this);
        budgetsRecyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        budgetsRecyclerView.setAdapter(adapter);

        setupTimeWindowControls(view);

        View.OnClickListener newBudgetClick = v -> showBudgetEditorDialog(null);
        view.findViewById(R.id.btnNewBudget).setOnClickListener(newBudgetClick);
        view.findViewById(R.id.btnEmptyCreateBudget).setOnClickListener(newBudgetClick);

        if (view instanceof NestedScrollView)
        {
            ((NestedScrollView) view).setOnScrollChangeListener(
                    (NestedScrollView.OnScrollChangeListener) (v, scrollX, scrollY, oldScrollX, oldScrollY) ->
                    {
                        if (!(getActivity() instanceof Host))
                        {
                            return;
                        }
                        if (scrollY > oldScrollY + 12)
                        {
                            ((Host) getActivity()).setFabExtended(false);
                        }
                        else if (scrollY < oldScrollY - 12 || scrollY == 0)
                        {
                            ((Host) getActivity()).setFabExtended(true);
                        }
                    });
        }

        return view;
    }

    private void setupTimeWindowControls(View root)
    {
        chipYear.setText(String.valueOf(selectedYear));

        chipThisMonth.setOnClickListener(v ->
        {
            if (!updatingChips)
            {
                activeWindow = TimeWindow.thisMonth();
                refreshData();
            }
        });

        chipLastMonth.setOnClickListener(v ->
        {
            if (!updatingChips)
            {
                activeWindow = TimeWindow.lastMonth();
                refreshData();
            }
        });

        chipYtd.setOnClickListener(v ->
        {
            if (!updatingChips)
            {
                activeWindow = TimeWindow.yearToDate();
                refreshData();
            }
        });

        chipYear.setOnClickListener(v ->
        {
            if (!updatingChips)
            {
                if (activeWindow.mode == TimeWindow.Mode.YEAR)
                {
                    showYearPickerDialog();
                }
                else
                {
                    activeWindow = TimeWindow.forYear(selectedYear);
                    refreshData();
                }
            }
        });

        chipCustom.setOnClickListener(v ->
        {
            if (!updatingChips)
            {
                showCustomDateRangePicker();
            }
        });

        btnPrevPeriod.setOnClickListener(v ->
        {
            if (activeWindow.supportsStepping())
            {
                activeWindow = activeWindow.step(-1);
                if (activeWindow.mode == TimeWindow.Mode.YEAR)
                {
                    selectedYear = activeWindow.year;
                }
                refreshData();
            }
        });

        btnNextPeriod.setOnClickListener(v ->
        {
            if (activeWindow.supportsStepping())
            {
                activeWindow = activeWindow.step(1);
                if (activeWindow.mode == TimeWindow.Mode.YEAR)
                {
                    selectedYear = activeWindow.year;
                }
                refreshData();
            }
        });

        periodLabel.setOnClickListener(v ->
        {
            if (activeWindow.mode == TimeWindow.Mode.YEAR)
            {
                showYearPickerDialog();
            }
            else if (activeWindow.mode == TimeWindow.Mode.CUSTOM)
            {
                showCustomDateRangePicker();
            }
        });
    }

    private void showYearPickerDialog()
    {
        List<Integer> years = db.getAvailableYears();
        String[] labels = new String[years.size()];
        int checkedIndex = 0;
        for (int i = 0; i < years.size(); i++)
        {
            labels[i] = String.valueOf(years.get(i));
            if (years.get(i) == selectedYear)
            {
                checkedIndex = i;
            }
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.selectYearTitle)
                .setSingleChoiceItems(labels, checkedIndex, (dialog, which) ->
                {
                    selectedYear = years.get(which);
                    activeWindow = TimeWindow.forYear(selectedYear);
                    refreshData();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showCustomDateRangePicker()
    {
        Pair<Long, Long> initialSelection = new Pair<>(
                CalendarUtil.localMsToUtcPickerMs(activeWindow.startMs),
                CalendarUtil.localMsToUtcPickerMs(activeWindow.endMs)
        );

        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.selectDateRangeTitle)
                .setSelection(initialSelection)
                .build();

        picker.addOnPositiveButtonClickListener(selection ->
        {
            if (selection != null && selection.first != null && selection.second != null)
            {
                long startLocal = CalendarUtil.utcPickerMsToLocalStartOfDay(selection.first);
                long endLocal = CalendarUtil.utcPickerMsToLocalEndOfDay(selection.second);
                activeWindow = TimeWindow.custom(startLocal, endLocal);
                refreshData();
            }
        });

        picker.addOnCancelListener(dialog -> syncChipSelection());
        picker.addOnNegativeButtonClickListener(v -> syncChipSelection());

        picker.show(getParentFragmentManager(), "custom_date_range");
    }

    private void syncChipSelection()
    {
        updatingChips = true;
        chipYear.setText(String.valueOf(selectedYear));

        chipThisMonth.setChecked(activeWindow.mode == TimeWindow.Mode.THIS_MONTH);
        chipLastMonth.setChecked(activeWindow.mode == TimeWindow.Mode.LAST_MONTH);
        chipYtd.setChecked(activeWindow.mode == TimeWindow.Mode.YTD);
        chipYear.setChecked(activeWindow.mode == TimeWindow.Mode.YEAR);
        chipCustom.setChecked(activeWindow.mode == TimeWindow.Mode.CUSTOM);

        if (activeWindow.mode == TimeWindow.Mode.MONTH)
        {
            chipThisMonth.setChecked(false);
            chipLastMonth.setChecked(false);
            chipYtd.setChecked(false);
            chipYear.setChecked(false);
            chipCustom.setChecked(false);
        }
        updatingChips = false;
    }

    @Override
    public void onResume()
    {
        super.onResume();
        refreshData();
    }

    void refreshData()
    {
        if (db == null || getContext() == null)
        {
            return;
        }

        syncChipSelection();

        boolean steppable = activeWindow.supportsStepping();
        btnPrevPeriod.setVisibility(steppable ? View.VISIBLE : View.GONE);
        btnNextPeriod.setVisibility(steppable ? View.VISIBLE : View.GONE);
        periodLabel.setText(activeWindow.getPeriodLabel(requireContext()));

        List<Budget> budgets = db.getBudgetsForRange(
                activeWindow.startMs,
                activeWindow.endMs,
                activeWindow.budgetMonthMultiplier
        );
        DBHelper.PeriodTotals totals = db.getPeriodTotals(activeWindow.startMs, activeWindow.endMs);

        bindSummaryCard(budgets, totals);

        if (budgets.isEmpty())
        {
            budgetsRecyclerView.setVisibility(View.GONE);
            emptyBudgetsCard.setVisibility(View.VISIBLE);
        }
        else
        {
            budgetsRecyclerView.setVisibility(View.VISIBLE);
            emptyBudgetsCard.setVisibility(View.GONE);
            adapter.submitList(budgets);
        }
    }

    private void bindSummaryCard(List<Budget> budgets, DBHelper.PeriodTotals totals)
    {
        Context context = requireContext();
        summaryTitle.setText(activeWindow.getSummaryTitle(context));

        int totalBudgetMax = 0;
        int totalBudgetedSpent = 0;
        for (Budget budget : budgets)
        {
            totalBudgetMax += budget.max;
            totalBudgetedSpent += budget.current;
        }
        // Include unbudgeted expenses in total period spending, without letting unbudgeted paychecks make spending negative.
        int totalSpent = totalBudgetedSpent + (int) Math.ceil(totals.unbudgetedExpenses);
        int displaySpent = Math.max(0, totalSpent);

        summarySpent.setText(CurrencyUtil.formatWhole(context, displaySpent));
        summaryBudgetTotal.setText(context.getString(
                R.string.ofBudgetFormat,
                CurrencyUtil.formatWhole(context, totalBudgetMax)
        ));

        int remaining = totalBudgetMax - displaySpent;
        int percent;
        if (totalBudgetMax > 0)
        {
            percent = (int) Math.round((displaySpent * 100.0) / totalBudgetMax);
        }
        else
        {
            percent = displaySpent > 0 ? 100 : 0;
        }
        int clampedPercent = Math.min(100, Math.max(0, percent));

        summaryPercent.setText(context.getString(R.string.percentFormat, Math.max(0, percent)));

        int indicatorColor;
        int trackColor;
        int badgeBgColor;
        int badgeTextColor;

        if (displaySpent > totalBudgetMax && (totalBudgetMax > 0 || displaySpent > 0))
        {
            indicatorColor = ContextCompat.getColor(context, R.color.status_danger);
            trackColor = ContextCompat.getColor(context, R.color.status_danger_track);
            badgeBgColor = ContextCompat.getColor(context, R.color.status_danger_bg);
            badgeTextColor = ContextCompat.getColor(context, R.color.status_danger_text);
            summaryRemainingBadge.setText(context.getString(
                    R.string.amountOverFormat,
                    CurrencyUtil.formatWhole(context, Math.abs(remaining))
            ));
        }
        else if (totalBudgetMax > 0 && percent >= 75)
        {
            indicatorColor = ContextCompat.getColor(context, R.color.status_warning);
            trackColor = ContextCompat.getColor(context, R.color.status_warning_track);
            badgeBgColor = ContextCompat.getColor(context, R.color.status_warning_bg);
            badgeTextColor = ContextCompat.getColor(context, R.color.status_warning_text);
            summaryRemainingBadge.setText(context.getString(
                    R.string.amountLeftFormat,
                    CurrencyUtil.formatWhole(context, Math.max(0, remaining))
            ));
        }
        else
        {
            indicatorColor = ContextCompat.getColor(context, R.color.brand_primary);
            trackColor = ContextCompat.getColor(context, R.color.progress_track_primary);
            badgeBgColor = ContextCompat.getColor(context, R.color.status_good_bg);
            badgeTextColor = ContextCompat.getColor(context, R.color.status_good_text);
            summaryRemainingBadge.setText(context.getString(
                    R.string.amountLeftFormat,
                    CurrencyUtil.formatWhole(context, Math.max(0, remaining))
            ));
        }

        summaryRemainingBadge.setBackgroundTintList(ColorStateList.valueOf(badgeBgColor));
        summaryRemainingBadge.setTextColor(badgeTextColor);
        summaryProgress.setIndicatorColor(indicatorColor);
        summaryProgress.setTrackColor(trackColor);
        summaryProgress.setMax(100);
        summaryProgress.setProgress(clampedPercent);

        summaryExpenses.setText(CurrencyUtil.formatWhole(context, (int) Math.ceil(totals.totalExpenses)));
        summaryRevenue.setText(CurrencyUtil.formatWhole(context, (int) Math.round(totals.totalRevenues)));
    }

    void showBudgetEditorDialog(@Nullable final Budget existingBudget)
    {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_budget_editor, null, false);

        TextInputLayout nameLayout = dialogView.findViewById(R.id.budgetNameInputLayout);
        TextInputEditText nameEdit = dialogView.findViewById(R.id.budgetNameEdit);
        TextInputLayout limitLayout = dialogView.findViewById(R.id.budgetLimitInputLayout);
        TextInputEditText limitEdit = dialogView.findViewById(R.id.budgetLimitEdit);

        String currencySymbol = AppPreferences.getResolvedCurrencySymbol(requireContext());
        if (!currencySymbol.isEmpty())
        {
            limitLayout.setPrefixText(currencySymbol);
        }

        final Budget storedBudget = existingBudget != null ? db.getBudgetStoredOnly(existingBudget.name) : null;
        if (storedBudget != null)
        {
            nameEdit.setText(storedBudget.name);
            limitEdit.setText(String.valueOf(storedBudget.max));
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(storedBudget == null ? R.string.addBudgetTitle : R.string.editBudgetTitle)
                .setView(dialogView)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v ->
        {
            nameLayout.setError(null);
            limitLayout.setError(null);

            String name = nameEdit.getText() != null ? nameEdit.getText().toString().trim() : "";
            String limitStr = limitEdit.getText() != null ? limitEdit.getText().toString().trim() : "";

            if (name.isEmpty())
            {
                nameLayout.setError(getString(R.string.budgetTypeMissing));
                return;
            }

            int limit;
            try
            {
                limit = Integer.parseInt(limitStr);
            }
            catch (NumberFormatException e)
            {
                limit = -1;
            }

            if (limit < 0)
            {
                limitLayout.setError(getString(R.string.budgetValueMissing));
                return;
            }

            boolean ok;
            if (storedBudget == null)
            {
                if (db.getBudgetStoredOnly(name) != null)
                {
                    nameLayout.setError(getString(R.string.budgetAlreadyExists));
                    return;
                }
                ok = db.insertBudget(name, limit);
            }
            else
            {
                if (!storedBudget.name.equals(name) && db.getBudgetStoredOnly(name) != null)
                {
                    nameLayout.setError(getString(R.string.budgetAlreadyExists));
                    return;
                }
                ok = db.renameBudget(storedBudget.name, name, limit);
            }

            if (ok)
            {
                dialog.dismiss();
                refreshData();
            }
        }));

        dialog.show();
    }

    @Override
    public void onBudgetClicked(Budget budget)
    {
        if (getActivity() instanceof Host)
        {
            ((Host) getActivity()).openTransactionsForBudget(budget.name, activeWindow);
        }
    }

    @Override
    public void onBudgetEdit(Budget budget)
    {
        showBudgetEditorDialog(budget);
    }

    @Override
    public void onBudgetDelete(Budget budget)
    {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.deleteBudgetTitle)
                .setMessage(getString(R.string.deleteBudgetMessage, budget.name))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) ->
                {
                    db.deleteBudget(budget.name);
                    refreshData();
                })
                .show();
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
