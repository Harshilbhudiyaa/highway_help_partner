package com.infowave.highwayhelppartner;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {

    private EditText etPhone;
    private Button btnLogin;

    private SessionManager sessionManager;
    private volatile String fcmToken = "";
    private volatile boolean fcmTriedOnce = false;

    // Debounce / single-flight guards
    private final AtomicBoolean loginInFlight = new AtomicBoolean(false);
    private final AtomicBoolean otpInFlight = new AtomicBoolean(false);

    // Keep references to cancel onDestroy
    private Call<JsonObject> loginCall;
    private Call<JsonObject> verifyCall;

    private CharSequence btnLoginOriginalText = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        if (sessionManager.isLoggedIn()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_login);

        etPhone = findViewById(R.id.etPhone);
        btnLogin = findViewById(R.id.btnLogin);
        btnLoginOriginalText = btnLogin.getText();

        // Hard-limit to 10 digits, Indian mobile format commonly 6-9 start
        etPhone.setFilters(new InputFilter[]{new InputFilter.LengthFilter(10)});
        etPhone.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                btnLogin.setEnabled(isValidPhone(s == null ? "" : s.toString()) && !loginInFlight.get());
            }
        });

        // Prefetch FCM token early; cache in SessionManager if you want (optional)
        fetchFcmToken(false);

        findViewById(R.id.tvGoToRegister).setOnClickListener(v -> {
            // quick-guard against accidental double taps
            v.setEnabled(false);
            startActivity(new Intent(this, RegisterActivity.class));
            v.postDelayed(() -> v.setEnabled(true), 600);
        });

        btnLogin.setOnClickListener(v -> attemptLogin());
        // Initial enabled state
        btnLogin.setEnabled(isValidPhone(etPhone.getText() == null ? "" : etPhone.getText().toString()));
    }

    private void attemptLogin() {
        if (loginInFlight.get()) return;

        final String phone = safeText(etPhone);
        if (!isValidPhone(phone)) {
            etPhone.setError("Enter valid 10-digit number");
            return;
        }

        setButtonLoading(true);

        // Ensure we have FCM token; don’t block forever if token is stubborn
        if (TextUtils.isEmpty(fcmToken) && !fcmTriedOnce) {
            // First time we notice empty—try once more aggressively, then proceed anyway
            fcmTriedOnce = true;
            fetchFcmToken(true /*showHint*/);
        }

        // Single-flight guard
        loginInFlight.set(true);

        ApiInterface api = ApiClient.getClient().create(ApiInterface.class);
        loginCall = api.loginMechanic("login", phone, nullSafe(fcmToken));
        loginCall.enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(@NonNull Call<JsonObject> call, @NonNull Response<JsonObject> response) {
                setButtonLoading(false);
                loginInFlight.set(false);

                if (!response.isSuccessful() || response.body() == null) {
                    toast("Server error. Try again.");
                    return;
                }
                JsonObject body = response.body();

                boolean success = getBool(body.get("success"), false);
                if (!success) {
                    String msg = getString(body.get("message"), "Login failed");
                    toast(msg);
                    return;
                }

                // If backend already returns mech_id or says verified, go straight in.
                String mechId = getString(body.get("mech_id"), null);
                boolean isVerified = getBool(body.get("is_verified"), false);
                boolean requiresOtp = getBool(body.get("requires_otp"), false);

                if (!TextUtils.isEmpty(mechId) || isVerified) {
                    // direct login
                    if (TextUtils.isEmpty(mechId)) {
                        // Some APIs may return user/mechanic object; adjust if needed
                        mechId = getString(body.get("id"), "0");
                    }
                    completeLogin(mechId);
                    return;
                }

                // Fallback: if API uses OTP flow (common: success==true meaning "OTP sent")
                if (requiresOtp || TextUtils.isEmpty(mechId)) {
                    showOtpSheet(phone);
                } else {
                    toast("Unexpected response. Please try again.");
                }
            }

            @Override
            public void onFailure(@NonNull Call<JsonObject> call, @NonNull Throwable t) {
                setButtonLoading(false);
                loginInFlight.set(false);
                toast("Network error. Please check connection.");
            }
        });
    }

    private void showOtpSheet(String phone) {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        sheet.setContentView(R.layout.bottom_sheet_otp);
        sheet.setCancelable(false);
        sheet.setCanceledOnTouchOutside(false);

        final EditText etOtp = sheet.findViewById(R.id.etOtpInput);
        final Button btnVerify = sheet.findViewById(R.id.btnVerifyOtp);

        if (etOtp == null || btnVerify == null) {
            // Layout safeguard
            toast("OTP view error.");
            return;
        }

        // 6-digit guard & UX
        etOtp.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        btnVerify.setEnabled(false);

        etOtp.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                btnVerify.setEnabled(s != null && s.length() == 6 && !otpInFlight.get());
            }
        });

        etOtp.setImeOptions(EditorInfo.IME_ACTION_DONE);
        etOtp.setOnEditorActionListener((v, actionId, event) -> {
            if (v.getText() != null && v.getText().length() == 6 && btnVerify.isEnabled()) {
                verifyOtp(phone, v.getText().toString(), sheet, btnVerify);
                return true;
            }
            return false;
        });

        btnVerify.setOnClickListener(v -> {
            if (otpInFlight.get()) return;
            String code = safeText(etOtp);
            if (code.length() != 6) {
                etOtp.setError("Enter 6-digit OTP");
                return;
            }
            verifyOtp(phone, code, sheet, btnVerify);
        });

        sheet.show();
    }

    private void verifyOtp(String phone, String otp, BottomSheetDialog sheet, Button btnVerify) {
        if (otpInFlight.get()) return;
        otpInFlight.set(true);
        btnVerify.setEnabled(false);
        btnVerify.setText("Verifying…");

        ApiInterface api = ApiClient.getClient().create(ApiInterface.class);
        verifyCall = api.verifyOtp(phone, otp);
        verifyCall.enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(@NonNull Call<JsonObject> call, @NonNull Response<JsonObject> response) {
                otpInFlight.set(false);
                btnVerify.setText("Verify");

                if (!response.isSuccessful() || response.body() == null) {
                    toast("Server error. Try again.");
                    btnVerify.setEnabled(true);
                    return;
                }
                JsonObject body = response.body();
                boolean success = getBool(body.get("success"), false);
                if (!success) {
                    toast("Wrong OTP");
                    btnVerify.setEnabled(true);
                    return;
                }

                String mechId = getString(body.get("mech_id"), null);
                if (TextUtils.isEmpty(mechId)) {
                    toast("Login data missing. Try again.");
                    btnVerify.setEnabled(true);
                    return;
                }

                sheet.dismiss();
                completeLogin(mechId);
            }

            @Override
            public void onFailure(@NonNull Call<JsonObject> call, @NonNull Throwable t) {
                otpInFlight.set(false);
                btnVerify.setText("Verify");
                btnVerify.setEnabled(true);
                toast("Network error. Please check connection.");
            }
        });
    }

    private void completeLogin(String mechId) {
        sessionManager.createLoginSession(mechId);
        // Optionally store latest FCM token if your SessionManager supports it
        // sessionManager.saveFcmToken(fcmToken);

        startActivity(new Intent(LoginActivity.this, MainActivity.class));
        finish();
    }

    /* -------------------- Utilities -------------------- */

    private void fetchFcmToken(boolean showHint) {
        if (showHint) toast("Setting up notifications…");

        FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(new OnCompleteListener<String>() {
                    @Override public void onComplete(@NonNull Task<String> task) {
                        if (!task.isSuccessful()) {
                            // Proceed without blocking; server may accept empty token
                            return;
                        }
                        fcmToken = task.getResult();
                        // If you maintain token in SessionManager, save it here
                        // sessionManager.saveFcmToken(fcmToken);
                    }
                });
    }

    private boolean isValidPhone(String phone) {
        // Indian mobile pattern (basic): starts 6-9 and 10 digits total
        return !TextUtils.isEmpty(phone) && phone.matches("^[6-9]\\d{9}$");
    }

    private String safeText(EditText et) {
        return et == null || et.getText() == null ? "" : et.getText().toString().trim();
    }

    private String nullSafe(String s) {
        return s == null ? "" : s;
    }

    private boolean getBool(JsonElement el, boolean def) {
        try { return el != null && el.getAsBoolean(); } catch (Exception e) { return def; }
    }

    private String getString(JsonElement el, String def) {
        try {
            if (el == null) return def;
            String v = el.getAsString();
            return TextUtils.isEmpty(v) ? def : v;
        } catch (Exception e) {
            return def;
        }
    }

    private void setButtonLoading(boolean loading) {
        if (btnLogin == null) return;
        if (loading) {
            btnLogin.setEnabled(false);
            btnLogin.setAlpha(0.6f);
            btnLogin.setText("Please wait…");
        } else {
            btnLogin.setEnabled(isValidPhone(safeText(etPhone)));
            btnLogin.setAlpha(1f);
            if (btnLoginOriginalText != null) btnLogin.setText(btnLoginOriginalText);
        }
    }

    private void toast(String msg) {
        Toast.makeText(LoginActivity.this, msg, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (loginCall != null) loginCall.cancel();
        if (verifyCall != null) verifyCall.cancel();
    }
}
