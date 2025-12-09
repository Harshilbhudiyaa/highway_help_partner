package com.infowave.highwayhelppartner;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class EarningsActivity extends AppCompatActivity {

    RecyclerView recyclerView;
    TextView tvTotalEarnings;
    ProgressBar progressBar;
    SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_earnings);

        tvTotalEarnings = findViewById(R.id.tvTotalEarnings);
        recyclerView = findViewById(R.id.recyclerView);
        progressBar = findViewById(R.id.progressBar);
        sessionManager = new SessionManager(this);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        fetchEarnings();
    }

    private void fetchEarnings() {
        progressBar.setVisibility(View.VISIBLE);
        String mechId = sessionManager.getMechId();

        ApiInterface api = ApiClient.getClient().create(ApiInterface.class);
        api.getEarnings(mechId).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    if (response.body().get("success").getAsBoolean()) {
                        // 1. Show Total Money
                        String total = response.body().get("total_earnings").getAsString();
                        tvTotalEarnings.setText("₹ " + total);

                        // 2. Show List
                        JsonArray data = response.body().getAsJsonArray("data");
                        List<JsonObject> list = new ArrayList<>();
                        for(JsonElement e : data) list.add(e.getAsJsonObject());

                        EarningsAdapter adapter = new EarningsAdapter(list);
                        recyclerView.setAdapter(adapter);
                    }
                }
            }
            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(EarningsActivity.this, "Network Error", Toast.LENGTH_SHORT).show();
            }
        });
    }
}