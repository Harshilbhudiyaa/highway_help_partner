package com.infowave.highwayhelppartner;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.text.HtmlCompat;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RegisterActivity extends AppCompatActivity {

    EditText etName, etPhone, etState, etCity;
    Spinner spinnerLanguage;
    ChipGroup chipGroupVehicle, chipGroupSkills;
    Button btnRegister;
    TextView tvGoToLogin;

    ImageView ivProfile;
    MaterialButton btnUploadPhoto;

    ApiInterface apiInterface;
    SessionManager sessionManager;

    String fcmToken = "";
    String profileImageBase64 = "";

    JsonArray serverData = new JsonArray();

    final List<String> selectedVehicles = new ArrayList<>();
    final List<String> selectedSkills = new ArrayList<>();
    final Map<String, JsonArray> vehicleServicesMap = new HashMap<>();

    // Dynamic translation nodes
    private final List<UiNode> uiNodes = new ArrayList<>();
    private final Map<String, String> translationMap = new HashMap<>(); // English -> translated
    private boolean baseCaptured = false;
    private boolean languageInitDone = false;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    ivProfile.setImageURI(uri);
                    profileImageBase64 = readUriAsBase64(uri);
                    toast(tr("Profile photo selected"));
                } else {
                    toast(tr("Profile upload failed"));
                }
            });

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

        ivProfile = findViewById(R.id.ivProfile);
        btnUploadPhoto = findViewById(R.id.btnUploadPhoto);

        // FCM token
        FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(new OnCompleteListener<String>() {
                    @Override
                    public void onComplete(@NonNull Task<String> task) {
                        if (!task.isSuccessful()) return;
                        fcmToken = task.getResult();
                    }
                });

        // Spinner setup (display only; we translate the rest of UI dynamically)
        String[] languages = {"English", "Hindi", "Gujarati"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, languages);
        spinnerLanguage.setAdapter(adapter);

        // Set spinner selection from saved pref
        setSpinnerSelection(LanguagePref.getLang(this));

        // Capture baseline English texts/hints from the whole screen (no new IDs needed)
        captureBaseUiNodesOnce();

        // Apply saved language (if not English)
        applyLanguage(LanguagePref.getLang(this));

        spinnerLanguage.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (!languageInitDone) {
                    languageInitDone = true;
                    return;
                }
                String langCode = (position == 1) ? "hi" : (position == 2) ? "gu" : "en";
                LanguagePref.setLang(RegisterActivity.this, langCode);
                applyLanguage(langCode);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });

        btnUploadPhoto.setOnClickListener(v -> pickImageLauncher.launch("image/*"));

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

            String langCode = LanguagePref.getLang(this);

            if (selectedVehicles.isEmpty()) {
                toast(tr("Select a Vehicle Type"));
                return;
            }
            if (selectedSkills.isEmpty()) {
                toast(tr("Select at least one Skill"));
                return;
            }

            if (TextUtils.isEmpty(name) || phone.length() != 10 || TextUtils.isEmpty(state) || TextUtils.isEmpty(city)) {
                toast(tr("Fill all details"));
                return;
            }

            String vehiclesCsv = joinCsv(selectedVehicles);
            String skillsCsv = joinCsv(selectedSkills);

            if (!TextUtils.isEmpty(fcmToken)) {
                registerMechanic(name, phone, skillsCsv, vehiclesCsv, langCode, state, city, profileImageBase64);
            } else {
                FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> {
                    fcmToken = token;
                    registerMechanic(name, phone, skillsCsv, vehiclesCsv, langCode, state, city, profileImageBase64);
                });
            }
        });
    }

    private void setSpinnerSelection(String lang) {
        int pos = 0;
        if ("hi".equals(lang)) pos = 1;
        else if ("gu".equals(lang)) pos = 2;
        spinnerLanguage.setSelection(pos, false);
    }

    // -------------------- Dynamic Translation --------------------

    private void captureBaseUiNodesOnce() {
        if (baseCaptured) return;
        View root = findViewById(android.R.id.content);
        collectUiNodes(root);
        baseCaptured = true;
    }

    private void collectUiNodes(View v) {
        // Do NOT translate chips (category/service names)
        if (v instanceof Chip) return;

        // Translate TextInputLayout hints
        if (v instanceof TextInputLayout) {
            TextInputLayout til = (TextInputLayout) v;
            CharSequence hint = til.getHint();
            if (!TextUtils.isEmpty(hint)) {
                uiNodes.add(new HintNode(til, hint.toString()));
            }
        }

        // Translate TextView/Button labels (exclude EditTexts)
        if (v instanceof TextView && !(v instanceof EditText)) {
            TextView tv = (TextView) v;
            CharSequence t = tv.getText();
            if (!TextUtils.isEmpty(t)) {
                uiNodes.add(new TextNode(tv, t.toString()));
            }
        }

        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) collectUiNodes(vg.getChildAt(i));
        }
    }

    private void applyLanguage(String langCode) {
        // Reset to base English first
        translationMap.clear();
        for (UiNode n : uiNodes) {
            n.apply(n.baseText);
        }

        if ("en".equals(langCode)) {
            return; // English baseline
        }

        // Build unique list to translate: all UI base strings + toast phrases used in code
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (UiNode n : uiNodes) unique.add(n.baseText);

        // Extra phrases used in Toast / button state
        unique.add("Fill all details");
        unique.add("Select a Vehicle Type");
        unique.add("Select at least one Skill");
        unique.add("Network Error");
        unique.add("Wrong OTP");
        unique.add("Failed to load categories");
        unique.add("Processing...");
        unique.add("Register");
        unique.add("Profile photo selected");
        unique.add("Profile upload failed");

        List<String> q = new ArrayList<>(unique);

        JsonObject body = new JsonObject();
        body.addProperty("target", langCode);

        JsonArray arr = new JsonArray();
        for (String s : q) arr.add(s);
        body.add("q", arr);

        apiInterface.translateUi(body).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (!response.isSuccessful() || response.body() == null) return;

                JsonObject b = response.body();
                if (!b.has("success") || !b.get("success").getAsBoolean()) return;
                if (!b.has("translations") || !b.get("translations").isJsonArray()) return;

                JsonArray trArr = b.getAsJsonArray("translations");
                if (trArr.size() != q.size()) return;

                translationMap.clear();
                for (int i = 0; i < q.size(); i++) {
                    String en = q.get(i);
                    String translatedHtml = trArr.get(i).getAsString();
                    String translated = HtmlCompat.fromHtml(translatedHtml, HtmlCompat.FROM_HTML_MODE_LEGACY).toString();
                    translationMap.put(en, translated);
                }

                // Apply translations to UI nodes
                for (UiNode n : uiNodes) {
                    n.apply(tr(n.baseText));
                }

                // If button currently in processing state, keep it translated
                CharSequence curBtn = btnRegister.getText();
                if (curBtn != null && curBtn.toString().equals("Processing...")) {
                    btnRegister.setText(tr("Processing..."));
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) { }
        });
    }

    private String tr(String english) {
        String v = translationMap.get(english);
        return (v == null || v.trim().isEmpty()) ? english : v;
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private abstract static class UiNode {
        final String baseText;
        UiNode(String base) { this.baseText = base; }
        abstract void apply(String text);
    }

    private static class TextNode extends UiNode {
        final TextView tv;
        TextNode(TextView tv, String base) { super(base); this.tv = tv; }
        @Override void apply(String text) { tv.setText(text); }
    }

    private static class HintNode extends UiNode {
        final TextInputLayout til;
        HintNode(TextInputLayout til, String base) { super(base); this.til = til; }
        @Override void apply(String text) { til.setHint(text); }
    }

    // -------------------- Categories / Chips --------------------

    private void fetchCategories() {
        apiInterface.getMetaData().enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    serverData = response.body().getAsJsonArray("data");
                    populateVehicles();
                } else {
                    toast(tr("Failed to load categories"));
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                toast(tr("Failed to load categories"));
            }
        });
    }

    private void populateVehicles() {
        chipGroupVehicle.removeAllViews();
        vehicleServicesMap.clear();
        selectedVehicles.clear();

        for (JsonElement element : serverData) {
            JsonObject cat = element.getAsJsonObject();
            String name = cat.get("name").getAsString();
            JsonArray services = cat.getAsJsonArray("services");

            vehicleServicesMap.put(name, services);

            Chip chip = new Chip(this);
            chip.setText(name);
            chip.setCheckable(true);

            chip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    if (!selectedVehicles.contains(name)) selectedVehicles.add(name);
                } else {
                    selectedVehicles.remove(name);
                }
                rebuildSkillsFromSelectedVehicles();
            });

            chipGroupVehicle.addView(chip);
        }

        chipGroupSkills.removeAllViews();
        selectedSkills.clear();
    }

    private void rebuildSkillsFromSelectedVehicles() {
        List<String> oldSelected = new ArrayList<>(selectedSkills);

        Set<String> unionSkills = new LinkedHashSet<>();
        for (String v : selectedVehicles) {
            JsonArray services = vehicleServicesMap.get(v);
            if (services == null) continue;

            for (JsonElement s : services) {
                JsonObject serviceObj = s.getAsJsonObject();
                String serviceName = serviceObj.get("name").getAsString();
                unionSkills.add(serviceName);
            }
        }

        chipGroupSkills.removeAllViews();
        selectedSkills.clear();

        for (String skillName : unionSkills) {
            Chip chip = new Chip(this);
            chip.setText(skillName);
            chip.setCheckable(true);

            boolean shouldCheck = oldSelected.contains(skillName);
            chip.setChecked(shouldCheck);
            if (shouldCheck) selectedSkills.add(skillName);

            chip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    if (!selectedSkills.contains(skillName)) selectedSkills.add(skillName);
                } else {
                    selectedSkills.remove(skillName);
                }
            });

            chipGroupSkills.addView(chip);
        }
    }

    // -------------------- Register / OTP --------------------

    private void registerMechanic(String name,
                                  String phone,
                                  String skillsCsv,
                                  String vehiclesCsv,
                                  String lang,
                                  String state,
                                  String city,
                                  String profileBase64) {

        btnRegister.setEnabled(false);
        btnRegister.setText(tr("Processing..."));

        Call<JsonObject> call = apiInterface.registerMechanic(
                "register",
                phone,
                name,
                fcmToken,
                skillsCsv,
                vehiclesCsv,
                lang,
                state,
                city,
                profileBase64
        );

        call.enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                btnRegister.setEnabled(true);
                btnRegister.setText(tr("Register"));

                if (response.isSuccessful() && response.body() != null) {
                    if (response.body().get("success").getAsBoolean()) {
                        showOtpSheet(phone);
                    } else {
                        Toast.makeText(RegisterActivity.this,
                                response.body().get("message").getAsString(),
                                Toast.LENGTH_LONG).show();
                    }
                } else {
                    toast(tr("Network Error"));
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                btnRegister.setEnabled(true);
                btnRegister.setText(tr("Register"));
                toast(tr("Network Error"));
            }
        });
    }

    private void showOtpSheet(String phone) {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        sheet.setContentView(R.layout.bottom_sheet_otp);

        EditText etOtp = sheet.findViewById(R.id.etOtpInput);
        View verifyBtn = sheet.findViewById(R.id.btnVerifyOtp);

        if (verifyBtn != null) {
            verifyBtn.setOnClickListener(v -> {
                if (etOtp == null) return;
                verifyOtp(phone, etOtp.getText().toString().trim(), sheet);
            });
        }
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
                        toast(tr("Wrong OTP"));
                    }
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) { }
        });
    }

    // -------------------- Helpers --------------------

    private String joinCsv(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (String s : items) {
            if (s == null) continue;
            s = s.trim();
            if (s.isEmpty()) continue;
            if (sb.length() > 0) sb.append(",");
            sb.append(s);
        }
        return sb.toString();
    }

    private String readUriAsBase64(Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return "";
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] data = new byte[4096];
            int nRead;
            while ((nRead = is.read(data, 0, data.length)) != -1) {
                buffer.write(data, 0, nRead);
            }
            byte[] bytes = buffer.toByteArray();
            return Base64.encodeToString(bytes, Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }
}
