package com.infowave.highwayhelppartner;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.messaging.FirebaseMessaging; // Import
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RegisterActivity extends AppCompatActivity {

    EditText etName, etPhone, etState, etCity;
    Spinner spinnerLanguage;
    ChipGroup chipGroupVehicle, chipGroupSkills;
    Button btnRegister;
    TextView tvGoToLogin;
    ApiInterface apiInterface;
    SessionManager sessionManager;

    // Token Variable
    String fcmToken = "";

    JsonArray serverData = new JsonArray();
    String selectedVehicle = "";
    List<String> selectedSkills = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        sessionManager = new SessionManager(this);
        apiInterface = ApiClient.getClient().create(ApiInterface.class);

        etName = findViewById(R.id.etName);
        etPhone = findViewById(R.id.etPhone);
        etState = findViewById(R.id.etState);
        etCity = findViewById(R.id.etCity);
        spinnerLanguage = findViewById(R.id.spinnerLanguage);
        chipGroupVehicle = findViewById(R.id.chipGroupVehicle);
        chipGroupSkills = findViewById(R.id.chipGroupSkills);
        btnRegister = findViewById(R.id.btnRegister);
        tvGoToLogin = findViewById(R.id.tvGoToLogin);

        // 1. Get FCM Token Immediately
        FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(new OnCompleteListener<String>() {
                    @Override
                    public void onComplete(@NonNull Task<String> task) {
                        if (!task.isSuccessful()) {
                            return;
                        }
                        fcmToken = task.getResult();
                    }
                });

        String[] languages = {"English", "Hindi", "Gujarati"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, languages);
        spinnerLanguage.setAdapter(adapter);

        fetchCategories();

        tvGoToLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });

        btnRegister.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String phone = etPhone.getText().toString().trim();
            String state = etState.getText().toString().trim();
            String city = etCity.getText().toString().trim();
            String lang = spinnerLanguage.getSelectedItem().toString();
            String langCode = lang.equals("Hindi") ? "hi" : (lang.equals("Gujarati") ? "gu" : "en");

            if(selectedVehicle.isEmpty()) {
                Toast.makeText(this, "Select a Vehicle Type", Toast.LENGTH_SHORT).show();
                return;
            }
            if(selectedSkills.isEmpty()) {
                Toast.makeText(this, "Select at least one Skill", Toast.LENGTH_SHORT).show();
                return;
            }

            StringBuilder skillsString = new StringBuilder();
            for(String s : selectedSkills) {
                skillsString.append(s).append(",");
            }

            if (!name.isEmpty() && phone.length() == 10 && !state.isEmpty() && !city.isEmpty()) {
                // Check if token is ready
                if(!fcmToken.isEmpty()) {
                    registerMechanic(name, phone, skillsString.toString(), selectedVehicle, langCode, state, city);
                } else {
                    // Retry token fetch if empty
                    FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> {
                        fcmToken = token;
                        registerMechanic(name, phone, skillsString.toString(), selectedVehicle, langCode, state, city);
                    });
                }
            } else {
                Toast.makeText(this, "Fill all details", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void fetchCategories() {
        apiInterface.getMetaData().enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if(response.isSuccessful() && response.body() != null) {
                    serverData = response.body().getAsJsonArray("data");
                    populateVehicles();
                }
            }
            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                Toast.makeText(RegisterActivity.this, "Failed to load categories", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void populateVehicles() {
        chipGroupVehicle.removeAllViews();
        for(JsonElement element : serverData) {
            JsonObject cat = element.getAsJsonObject();
            String name = cat.get("name").getAsString();

            Chip chip = new Chip(this);
            chip.setText(name);
            chip.setCheckable(true);
            chip.setOnCheckedChangeListener((view, isChecked) -> {
                if(isChecked) {
                    selectedVehicle = name;
                    populateSkills(cat.getAsJsonArray("services"));
                }
            });
            chipGroupVehicle.addView(chip);
        }
    }

    private void populateSkills(JsonArray services) {
        chipGroupSkills.removeAllViews();
        selectedSkills.clear();

        for(JsonElement s : services) {
            JsonObject serviceObj = s.getAsJsonObject();
            String serviceName = serviceObj.get("name").getAsString();

            Chip chip = new Chip(this);
            chip.setText(serviceName);
            chip.setCheckable(true);

            chip.setOnCheckedChangeListener((view, isChecked) -> {
                if(isChecked) {
                    selectedSkills.add(serviceName);
                } else {
                    selectedSkills.remove(serviceName);
                }
            });
            chipGroupSkills.addView(chip);
        }
    }

    private void registerMechanic(String name, String phone, String skills, String vehicleType, String lang, String state, String city) {
        btnRegister.setEnabled(false);
        btnRegister.setText("Processing...");

        // Pass fcmToken here
        Call<JsonObject> call = apiInterface.registerMechanic("register", phone, name, fcmToken, skills, vehicleType, lang, state, city);

        call.enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                btnRegister.setEnabled(true);
                btnRegister.setText("Register");

                if (response.isSuccessful() && response.body() != null) {
                    if (response.body().get("success").getAsBoolean()) {
                        showOtpSheet(phone);
                    } else {
                        Toast.makeText(RegisterActivity.this, response.body().get("message").getAsString(), Toast.LENGTH_LONG).show();
                    }
                }
            }
            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                btnRegister.setEnabled(true);
                btnRegister.setText("Register");
                Toast.makeText(RegisterActivity.this, "Network Error", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showOtpSheet(String phone) {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        sheet.setContentView(R.layout.bottom_sheet_otp);

        EditText etOtp = sheet.findViewById(R.id.etOtpInput);
        sheet.findViewById(R.id.btnVerifyOtp).setOnClickListener(v -> {
            verifyOtp(phone, etOtp.getText().toString(), sheet);
        });
        sheet.show();
    }

    private void verifyOtp(String phone, String otp, BottomSheetDialog sheet) {
        apiInterface.verifyOtp(phone, otp).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    if (response.body().get("success").getAsBoolean()) {
                        String mechId = response.body().get("mech_id").getAsString();
                        sessionManager.createLoginSession(mechId);

                        sheet.dismiss();
                        startActivity(new Intent(RegisterActivity.this, MainActivity.class));
                        finishAffinity();
                    } else {
                        Toast.makeText(RegisterActivity.this, "Wrong OTP", Toast.LENGTH_SHORT).show();
                    }
                }
            }
            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {}
        });
    }
}