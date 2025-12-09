package com.infowave.highwayhelppartner;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.messaging.FirebaseMessaging; // Import Zaroori Hai
import com.google.gson.JsonObject;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {

    EditText etPhone;
    Button btnLogin;
    SessionManager sessionManager;
    String fcmToken = ""; // Token yahan store hoga

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        if (sessionManager.isLoggedIn()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }

        setContentView(R.layout.activity_login);

        etPhone = findViewById(R.id.etPhone);
        btnLogin = findViewById(R.id.btnLogin);

        // 1. FIREBASE TOKEN GENERATE KARO (Sabse Important)
        FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(new OnCompleteListener<String>() {
                    @Override
                    public void onComplete(@NonNull Task<String> task) {
                        if (!task.isSuccessful()) {
                            return;
                        }
                        // Get new FCM registration token
                        fcmToken = task.getResult();
                        // Toast.makeText(LoginActivity.this, "Token Generated", Toast.LENGTH_SHORT).show(); // Debugging
                    }
                });

        findViewById(R.id.tvGoToRegister).setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
        });

        btnLogin.setOnClickListener(v -> {
            String phone = etPhone.getText().toString().trim();
            if(phone.length() == 10) {
                if(!fcmToken.isEmpty()) {
                    loginMechanic(phone);
                } else {
                    // Agar token abhi tak nahi aaya, toh dubara koshish karo ya user ko wait karao
                    Toast.makeText(this, "Setting up notifications... Try again in 2 sec", Toast.LENGTH_SHORT).show();
                    // Retry fetching token
                    FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> fcmToken = token);
                }
            } else {
                etPhone.setError("Enter 10 digit number");
            }
        });
    }

    private void loginMechanic(String phone) {
        btnLogin.setEnabled(false);
        ApiInterface api = ApiClient.getClient().create(ApiInterface.class);

        // 2. TOKEN KO API MEIN BHEJO
        api.loginMechanic("login", phone, fcmToken).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                btnLogin.setEnabled(true);
                if (response.isSuccessful() && response.body() != null) {
                    if (response.body().get("success").getAsBoolean()) {
                        showOtpSheet(phone);
                    } else {
                        Toast.makeText(LoginActivity.this, response.body().get("message").getAsString(), Toast.LENGTH_LONG).show();
                    }
                }
            }
            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                btnLogin.setEnabled(true);
                Toast.makeText(LoginActivity.this, "Network Error", Toast.LENGTH_SHORT).show();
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
        ApiInterface api = ApiClient.getClient().create(ApiInterface.class);
        api.verifyOtp(phone, otp).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    if (response.body().get("success").getAsBoolean()) {
                        String mechId = response.body().get("mech_id").getAsString();
                        sessionManager.createLoginSession(mechId);
                        sheet.dismiss();
                        startActivity(new Intent(LoginActivity.this, MainActivity.class));
                        finish();
                    } else {
                        Toast.makeText(LoginActivity.this, "Wrong OTP", Toast.LENGTH_SHORT).show();
                    }
                }
            }
            @Override public void onFailure(Call<JsonObject> call, Throwable t) {}
        });
    }
}