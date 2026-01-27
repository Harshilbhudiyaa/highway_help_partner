package com.infowave.highwayhelppartner;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonObject;

import java.util.concurrent.atomic.AtomicBoolean;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileActivity extends AppCompatActivity {

    private TextView tvName, tvPhone, tvRating, tvSpeciality, tvSkills;
    private Button btnLogout;
    private SessionManager sessionManager;

    private Call<JsonObject> profileCall;
    private final AtomicBoolean logoutInProgress = new AtomicBoolean(false);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        sessionManager = new SessionManager(this);

        // === Session guard: if not logged in, bounce to Login ===
        if (!sessionManager.isLoggedIn() || TextUtils.isEmpty(sessionManager.getMechId())) {
            navigateToLoginAndFinish();
            return;
        }

        tvName = findViewById(R.id.tvName);
        tvPhone = findViewById(R.id.tvPhone);
        tvRating = findViewById(R.id.tvRating);
        tvSpeciality = findViewById(R.id.tvSpeciality);
        tvSkills = findViewById(R.id.tvSkills);
        btnLogout = findViewById(R.id.btnLogout);

        fetchProfile();

        btnLogout.setOnClickListener(v -> {
            // Debounce: ignore rapid taps
            if (logoutInProgress.getAndSet(true)) return;

            // Disable button to prevent multiple clicks
            btnLogout.setEnabled(false);
            btnLogout.setAlpha(0.6f);

            // === Clear ALL app SharedPreferences files ===
            // 1) Session prefs (MechanicSession)
            getSharedPreferences("MechanicSession", MODE_PRIVATE)
                    .edit().clear().apply();

            // 2) Language / other app prefs (LanguagePref uses "app_prefs")
            getSharedPreferences("app_prefs", MODE_PRIVATE)
                    .edit().clear().apply();

            // (If you have more pref files, clear them here similarly.)

            // === Navigate to Login as fresh root; no back to this screen ===
            navigateToLoginAndFinish();
        });
    }

    private void fetchProfile() {
        String mechId = sessionManager.getMechId();
        if (TextUtils.isEmpty(mechId)) {
            navigateToLoginAndFinish();
            return;
        }

        ApiInterface api = ApiClient.getClient().create(ApiInterface.class);
        profileCall = api.getProfile(mechId);
        profileCall.enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (!isFinishing() && !isDestroyed()) {
                    if (response.isSuccessful() && response.body() != null) {
                        JsonObject body = response.body();
                        if (getBool(body, "success", false)) {
                            JsonObject data = body.getAsJsonObject("data");
                            // Safe reads with defaults
                            tvName.setText(getString(data, "name", "—"));
                            tvPhone.setText("+91 " + getString(data, "phone", "—"));
                            tvRating.setText(getString(data, "rating", "—") + " ⭐");
                            tvSpeciality.setText(getString(data, "vehicle_speciality", "—"));
                            tvSkills.setText(getString(data, "skills", "None"));
                        } else {
                            Toast.makeText(ProfileActivity.this, "Failed to load profile", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        Toast.makeText(ProfileActivity.this, "Failed to load profile", Toast.LENGTH_SHORT).show();
                    }
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(ProfileActivity.this, "Failed to load profile", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void navigateToLoginAndFinish() {
        Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        // No back to Profile or any previous screen
        finish();
    }

    // ---- Safe JSON helpers ----
    private static String getString(JsonObject obj, String key, String def) {
        try {
            if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
                String v = obj.get(key).getAsString();
                return TextUtils.isEmpty(v) ? def : v;
            }
        } catch (Exception ignore) {}
        return def;
    }

    private static boolean getBool(JsonObject obj, String key, boolean def) {
        try {
            if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
                return obj.get(key).getAsBoolean();
            }
        } catch (Exception ignore) {}
        return def;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (profileCall != null) profileCall.cancel();
    }
}
