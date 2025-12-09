package com.infowave.highwayhelppartner;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.gson.JsonObject;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileActivity extends AppCompatActivity {

    TextView tvName, tvPhone, tvRating, tvSpeciality, tvSkills;
    Button btnLogout;
    SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        sessionManager = new SessionManager(this);

        tvName = findViewById(R.id.tvName);
        tvPhone = findViewById(R.id.tvPhone);
        tvRating = findViewById(R.id.tvRating);
        tvSpeciality = findViewById(R.id.tvSpeciality);
        tvSkills = findViewById(R.id.tvSkills);
        btnLogout = findViewById(R.id.btnLogout);

        fetchProfile();

        btnLogout.setOnClickListener(v -> {
            sessionManager.logoutUser(); // Session clear karo (SessionManager mein ye method add karna padega niche dekho)
            Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void fetchProfile() {
        String mechId = sessionManager.getMechId();
        ApiInterface api = ApiClient.getClient().create(ApiInterface.class);

        api.getProfile(mechId).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    if (response.body().get("success").getAsBoolean()) {
                        JsonObject data = response.body().getAsJsonObject("data");

                        tvName.setText(data.get("name").getAsString());
                        tvPhone.setText("+91 " + data.get("phone").getAsString());
                        tvRating.setText(data.get("rating").getAsString() + " ⭐");
                        tvSpeciality.setText(data.get("vehicle_speciality").getAsString());

                        if(data.has("skills") && !data.get("skills").isJsonNull()) {
                            tvSkills.setText(data.get("skills").getAsString());
                        } else {
                            tvSkills.setText("None");
                        }
                    }
                }
            }
            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                Toast.makeText(ProfileActivity.this, "Failed to load profile", Toast.LENGTH_SHORT).show();
            }
        });
    }
}