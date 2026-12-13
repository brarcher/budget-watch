package protect.budgetwatch;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Single-column date-grouped RecyclerView adapter for transactions.
 */
class TransactionListAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder>
{
    private static final int VIEW_TYPE_HEADER = 0;
    private static final int VIEW_TYPE_ROW = 1;

    interface Listener
    {
        void onTransactionClicked(Transaction transaction);
    }

    private static class Item
    {
        final String headerText;
        final Transaction transaction;

        Item(String headerText)
        {
            this.headerText = headerText;
            this.transaction = null;
        }

        Item(Transaction transaction)
        {
            this.headerText = null;
            this.transaction = transaction;
        }
    }

    private final List<Item> items = new ArrayList<>();
    private final Listener listener;

    TransactionListAdapter(Listener listener)
    {
        this.listener = listener;
    }

    void submitTransactions(Context context, List<Transaction> transactions)
    {
        items.clear();
        String lastDateKey = null;

        Calendar today = Calendar.getInstance();
        Calendar yesterday = Calendar.getInstance();
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        int currentYear = today.get(Calendar.YEAR);

        SimpleDateFormat dayKeyFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat sameYearFmt = new SimpleDateFormat("MMM d", Locale.getDefault());
        SimpleDateFormat otherYearFmt = new SimpleDateFormat("MMM d, yyyy", Locale.getDefault());

        for (Transaction tx : transactions)
        {
            Date date = new Date(tx.dateMs);
            String key = dayKeyFmt.format(date);
            if (!key.equals(lastDateKey))
            {
                Calendar txCal = Calendar.getInstance();
                txCal.setTimeInMillis(tx.dateMs);

                String header;
                if (isSameDay(txCal, today))
                {
                    header = context.getString(R.string.today) + " — " + sameYearFmt.format(date);
                }
                else if (isSameDay(txCal, yesterday))
                {
                    header = context.getString(R.string.yesterday) + " — " + sameYearFmt.format(date);
                }
                else if (txCal.get(Calendar.YEAR) == currentYear)
                {
                    header = sameYearFmt.format(date);
                }
                else
                {
                    header = otherYearFmt.format(date);
                }
                items.add(new Item(header));
                lastDateKey = key;
            }
            items.add(new Item(tx));
        }

        notifyDataSetChanged();
    }

    private static boolean isSameDay(Calendar a, Calendar b)
    {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    @Override
    public int getItemViewType(int position)
    {
        return items.get(position).transaction == null ? VIEW_TYPE_HEADER : VIEW_TYPE_ROW;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType)
    {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_HEADER)
        {
            View view = inflater.inflate(R.layout.item_date_header, parent, false);
            return new HeaderViewHolder(view);
        }
        View view = inflater.inflate(R.layout.item_transaction_row, parent, false);
        return new TransactionViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position)
    {
        Item item = items.get(position);
        if (holder instanceof HeaderViewHolder)
        {
            ((HeaderViewHolder) holder).headerText.setText(item.headerText);
        }
        else if (holder instanceof TransactionViewHolder && item.transaction != null)
        {
            ((TransactionViewHolder) holder).bind(item.transaction, listener);
        }
    }

    @Override
    public int getItemCount()
    {
        return items.size();
    }

    static class HeaderViewHolder extends RecyclerView.ViewHolder
    {
        final TextView headerText;

        HeaderViewHolder(@NonNull View itemView)
        {
            super(itemView);
            headerText = itemView.findViewById(R.id.dateHeaderText);
        }
    }

    static class TransactionViewHolder extends RecyclerView.ViewHolder
    {
        private final TextView nameText;
        private final TextView budgetTag;
        private final TextView subtitleText;
        private final TextView amountText;

        TransactionViewHolder(@NonNull View itemView)
        {
            super(itemView);
            nameText = itemView.findViewById(R.id.transactionName);
            budgetTag = itemView.findViewById(R.id.transactionBudgetTag);
            subtitleText = itemView.findViewById(R.id.transactionSubtitle);
            amountText = itemView.findViewById(R.id.transactionAmount);
        }

        void bind(final Transaction tx, final Listener listener)
        {
            Context context = itemView.getContext();

            String title = tx.description.isEmpty()
                    ? (tx.type == DBHelper.TransactionDbIds.REVENUE
                            ? context.getString(R.string.revenueSingular)
                            : context.getString(R.string.expenseSingular))
                    : tx.description;
            nameText.setText(title);

            if (tx.budget.isEmpty())
            {
                budgetTag.setVisibility(View.GONE);
            }
            else
            {
                budgetTag.setVisibility(View.VISIBLE);
                budgetTag.setText(tx.budget);
            }

            StringBuilder subtitle = new StringBuilder();
            if (!tx.account.isEmpty())
            {
                subtitle.append(tx.account);
            }
            if (!tx.note.isEmpty())
            {
                if (subtitle.length() > 0)
                {
                    subtitle.append(" · ");
                }
                subtitle.append(tx.note);
            }

            if (subtitle.length() == 0)
            {
                subtitleText.setVisibility(View.GONE);
            }
            else
            {
                subtitleText.setVisibility(View.VISIBLE);
                subtitleText.setText(subtitle.toString());
            }

            amountText.setText(CurrencyUtil.formatSignedTransaction(context, tx.type, tx.value));
            int amountColor = tx.type == DBHelper.TransactionDbIds.REVENUE
                    ? ContextCompat.getColor(context, R.color.revenue_amount)
                    : ContextCompat.getColor(context, R.color.expense_amount);
            amountText.setTextColor(amountColor);

            itemView.setOnClickListener(v -> listener.onTransactionClicked(tx));
        }
    }
}
