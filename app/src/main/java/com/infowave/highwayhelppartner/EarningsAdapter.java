package com.infowave.highwayhelppartner;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.gson.JsonObject;
import java.util.List;

public class EarningsAdapter extends RecyclerView.Adapter<EarningsAdapter.ViewHolder> {

    private List<JsonObject> list;

    public EarningsAdapter(List<JsonObject> list) {
        this.list = list;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_earning, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        JsonObject item = list.get(position);

        String issue = item.get("vehicle_category").getAsString() + " - " + item.get("issue_type").getAsString();
        String date = item.get("created_at").getAsString();
        String amount = "₹" + item.get("total_amount").getAsString();
        String customer = "Cust: " + (item.has("user_name") && !item.get("user_name").isJsonNull() ? item.get("user_name").getAsString() : "Unknown");

        holder.tvIssue.setText(issue);
        holder.tvDate.setText(date);
        holder.tvAmount.setText(amount);
        holder.tvCustomer.setText(customer);
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvIssue, tvDate, tvAmount, tvCustomer;
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvIssue = itemView.findViewById(R.id.tvIssue);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvCustomer = itemView.findViewById(R.id.tvCustomer);
        }
    }
}