package protect.budgetwatch;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;

/**
 * Single-column RecyclerView adapter for Material 3 budget cards.
 */
class BudgetListAdapter extends RecyclerView.Adapter<BudgetListAdapter.BudgetViewHolder>
{
    interface Listener
    {
        void onBudgetClicked(Budget budget);
        void onBudgetEdit(Budget budget);
        void onBudgetDelete(Budget budget);
    }

    private final List<Budget> items = new ArrayList<>();
    private final Listener listener;

    BudgetListAdapter(Listener listener)
    {
        this.listener = listener;
    }

    void submitList(List<Budget> newItems)
    {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public BudgetViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType)
    {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_budget_card, parent, false);
        return new BudgetViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull BudgetViewHolder holder, int position)
    {
        holder.bind(items.get(position), listener);
    }

    @Override
    public int getItemCount()
    {
        return items.size();
    }

    static class BudgetViewHolder extends RecyclerView.ViewHolder
    {
        private final TextView nameText;
        private final TextView remainingText;
        private final TextView fractionText;
        private final TextView percentText;
        private final LinearProgressIndicator progressIndicator;
        private final ImageButton moreButton;

        BudgetViewHolder(@NonNull View itemView)
        {
            super(itemView);
            nameText = itemView.findViewById(R.id.budgetName);
            remainingText = itemView.findViewById(R.id.budgetRemaining);
            fractionText = itemView.findViewById(R.id.budgetFraction);
            percentText = itemView.findViewById(R.id.budgetPercent);
            progressIndicator = itemView.findViewById(R.id.budgetProgress);
            moreButton = itemView.findViewById(R.id.btnBudgetMore);
        }

        void bind(final Budget budget, final Listener listener)
        {
            Context context = itemView.getContext();
            nameText.setText(budget.name);

            String spentStr = CurrencyUtil.formatWhole(context, budget.current);
            String maxStr = CurrencyUtil.formatWhole(context, budget.max);
            fractionText.setText(context.getString(R.string.budgetFractionFormat, spentStr, maxStr));

            int remaining = budget.max - budget.current;
            int percent;
            if (budget.max > 0)
            {
                percent = (int) Math.round((budget.current * 100.0) / budget.max);
            }
            else
            {
                percent = budget.current > 0 ? 100 : 0;
            }
            int displayPercent = Math.max(0, percent);
            percentText.setText(context.getString(R.string.percentFormat, displayPercent));

            int indicatorColor;
            int trackColor;
            int statusTextColor;

            if (budget.current > budget.max && (budget.max > 0 || budget.current > 0))
            {
                indicatorColor = ContextCompat.getColor(context, R.color.status_danger);
                trackColor = ContextCompat.getColor(context, R.color.status_danger_track);
                statusTextColor = ContextCompat.getColor(context, R.color.status_danger);
                remainingText.setText(context.getString(
                        R.string.amountOverFormat,
                        CurrencyUtil.formatWhole(context, Math.abs(remaining))
                ));
            }
            else if (budget.max > 0 && percent >= 75)
            {
                indicatorColor = ContextCompat.getColor(context, R.color.status_warning);
                trackColor = ContextCompat.getColor(context, R.color.status_warning_track);
                statusTextColor = ContextCompat.getColor(context, R.color.text_primary);
                remainingText.setText(context.getString(
                        R.string.amountLeftFormat,
                        CurrencyUtil.formatWhole(context, Math.max(0, remaining))
                ));
            }
            else
            {
                indicatorColor = ContextCompat.getColor(context, R.color.status_good);
                trackColor = ContextCompat.getColor(context, R.color.status_good_track);
                statusTextColor = ContextCompat.getColor(context, R.color.text_primary);
                remainingText.setText(context.getString(
                        R.string.amountLeftFormat,
                        CurrencyUtil.formatWhole(context, Math.max(0, remaining))
                ));
            }

            remainingText.setTextColor(statusTextColor);
            progressIndicator.setIndicatorColor(indicatorColor);
            progressIndicator.setTrackColor(trackColor);
            progressIndicator.setMax(100);
            progressIndicator.setProgress(Math.min(100, Math.max(0, displayPercent)));

            itemView.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    listener.onBudgetClicked(budget);
                }
            });

            moreButton.setOnClickListener(new View.OnClickListener()
            {
                @Override
                public void onClick(View v)
                {
                    PopupMenu popup = new PopupMenu(v.getContext(), v);
                    popup.getMenu().add(0, 1, 0, R.string.edit);
                    popup.getMenu().add(0, 2, 1, R.string.delete);
                    popup.setOnMenuItemClickListener(item ->
                    {
                        if (item.getItemId() == 1)
                        {
                            listener.onBudgetEdit(budget);
                            return true;
                        }
                        if (item.getItemId() == 2)
                        {
                            listener.onBudgetDelete(budget);
                            return true;
                        }
                        return false;
                    });
                    popup.show();
                }
            });
        }
    }
}
