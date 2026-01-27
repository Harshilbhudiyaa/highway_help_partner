package com.infowave.highwayhelppartner;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.TextUtils;
import android.util.Base64;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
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
import androidx.appcompat.widget.ListPopupWindow;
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
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RegisterActivity extends AppCompatActivity {

    private EditText etName, etPhone, etState, etCity;
    private Spinner spinnerLanguage;
    private ChipGroup chipGroupVehicle, chipGroupSkills;
    private Button btnRegister;
    private TextView tvGoToLogin;

    private ImageView ivProfile;
    private MaterialButton btnUploadPhoto;

    private ApiInterface apiInterface;
    private SessionManager sessionManager;

    private String fcmToken = "";
    private String profileImageBase64 = "";

    private JsonArray serverData = new JsonArray();

    private final List<String> selectedVehicles = new ArrayList<>();
    private final List<String> selectedSkills = new ArrayList<>();
    private final Map<String, JsonArray> vehicleServicesMap = new HashMap<>();

    // Dynamic translation nodes
    private final List<UiNode> uiNodes = new ArrayList<>();
    private final Map<String, String> translationMap = new HashMap<>(); // English -> translated
    private boolean baseCaptured = false;
    private boolean languageInitDone = false;

    // Debounce / single-flight guards
    private final AtomicBoolean registerInFlight = new AtomicBoolean(false);
    private final AtomicBoolean otpInFlight = new AtomicBoolean(false);
    private final AtomicBoolean navInFlight = new AtomicBoolean(false);

    // Retrofit calls to cancel onDestroy
    private Call<JsonObject> registerCall;
    private Call<JsonObject> metaCall;
    private Call<JsonObject> translateCall;
    private Call<JsonObject> verifyCall;

    private BottomSheetDialog otpSheet;

    private static final String STATE_SELECTED_VEHICLES = "state_selected_vehicles";
    private static final String STATE_SELECTED_SKILLS = "state_selected_skills";
    private static final String STATE_PROFILE_BASE64 = "state_profile_b64";
    private static final String STATE_KEY_STATE = "sel_state";
    private static final String STATE_KEY_CITY = "sel_city";

    // --- Static data for State → Cities/Villages dropdowns ---
    private static final List<String> STATES = Arrays.asList(
            "Gujarat", "Maharashtra", "Rajasthan", "Madhya Pradesh", "Uttar Pradesh",
            "Delhi", "Karnataka", "Tamil Nadu", "Telangana", "West Bengal",
            "Punjab", "Haryana", "Bihar", "Kerala", "Odisha",
            "Assam", "Goa", "Uttarakhand"
    );

    private static final Map<String, List<String>> STATE_CITY_MAP = new LinkedHashMap<>();
    static {
        STATE_CITY_MAP.put("Gujarat", Arrays.asList(
                "Ahmedabad", "Surat", "Vadodara", "Rajkot", "Bhavnagar",
                "Gandhinagar", "Jamnagar", "Junagadh", "Anand", "Nadiad",
                "Vapi", "Navsari", "Bharuch", "Bhuj", "Morbi",
                "Mehsana", "Porbandar", "Amreli"
        ));
        STATE_CITY_MAP.put("Maharashtra", Arrays.asList("Mumbai", "Pune", "Nagpur", "Nashik", "Thane"));
        STATE_CITY_MAP.put("Rajasthan", Arrays.asList("Jaipur", "Udaipur", "Jodhpur", "Kota", "Ajmer"));
        STATE_CITY_MAP.put("Madhya Pradesh", Arrays.asList("Indore", "Bhopal", "Gwalior", "Jabalpur", "Ujjain"));
        STATE_CITY_MAP.put("Uttar Pradesh", Arrays.asList("Lucknow", "Kanpur", "Varanasi", "Noida", "Ghaziabad"));
        STATE_CITY_MAP.put("Delhi", Arrays.asList("New Delhi", "Dwarka", "Rohini", "Saket", "Karol Bagh"));
        STATE_CITY_MAP.put("Karnataka", Arrays.asList("Bengaluru", "Mysuru", "Mangaluru", "Hubballi", "Belagavi"));
        STATE_CITY_MAP.put("Tamil Nadu", Arrays.asList("Chennai", "Coimbatore", "Madurai", "Salem", "Tiruchirappalli"));
        STATE_CITY_MAP.put("Telangana", Arrays.asList("Hyderabad", "Warangal", "Nizamabad", "Karimnagar", "Khammam"));
        STATE_CITY_MAP.put("West Bengal", Arrays.asList("Kolkata", "Howrah", "Durgapur", "Siliguri", "Asansol"));
        STATE_CITY_MAP.put("Punjab", Arrays.asList("Ludhiana", "Amritsar", "Jalandhar", "Patiala", "Bathinda"));
        STATE_CITY_MAP.put("Haryana", Arrays.asList("Gurugram", "Faridabad", "Panipat", "Ambala", "Hisar"));
        STATE_CITY_MAP.put("Bihar", Arrays.asList("Patna", "Gaya", "Bhagalpur", "Muzaffarpur", "Purnea"));
        STATE_CITY_MAP.put("Kerala", Arrays.asList("Kochi", "Thiruvananthapuram", "Kozhikode", "Thrissur", "Kollam"));
        STATE_CITY_MAP.put("Odisha", Arrays.asList("Bhubaneswar", "Cuttack", "Rourkela", "Sambalpur", "Berhampur"));
        STATE_CITY_MAP.put("Assam", Arrays.asList("Guwahati", "Silchar", "Dibrugarh", "Jorhat", "Tinsukia"));
        STATE_CITY_MAP.put("Goa", Arrays.asList("Panaji", "Margao", "Mapusa", "Vasco da Gama", "Ponda"));
        STATE_CITY_MAP.put("Uttarakhand", Arrays.asList("Dehradun", "Haridwar", "Rishikesh", "Haldwani", "Roorkee"));
    }

    // Dropdown popups
    private ListPopupWindow statePopup;
    private ListPopupWindow cityPopup;

    private String selectedState = "";
    private String selectedCity  = "";

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    ivProfile.setImageURI(uri);
                    profileImageBase64 = readUriAsBase64Compressed(uri);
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

        // Restore rotation state (if any)
        if (savedInstanceState != null) {
            ArrayList<String> v = savedInstanceState.getStringArrayList(STATE_SELECTED_VEHICLES);
            ArrayList<String> s = savedInstanceState.getStringArrayList(STATE_SELECTED_SKILLS);
            String b64 = savedInstanceState.getString(STATE_PROFILE_BASE64, "");
            if (v != null) selectedVehicles.addAll(v);
            if (s != null) selectedSkills.addAll(s);
            profileImageBase64 = b64;

            selectedState = savedInstanceState.getString(STATE_KEY_STATE, "");
            selectedCity  = savedInstanceState.getString(STATE_KEY_CITY, "");
        }

        // FCM token (non-blocking)
        FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(new OnCompleteListener<String>() {
                    @Override public void onComplete(@NonNull Task<String> task) {
                        if (!task.isSuccessful()) return;
                        fcmToken = task.getResult();
                    }
                });

        // Language spinner
        String[] languages = {"English", "Hindi", "Gujarati"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, languages);
        spinnerLanguage.setAdapter(adapter);
        setSpinnerSelection(LanguagePref.getLang(this));

        // Capture baseline English texts/hints
        captureBaseUiNodesOnce();
        // Apply saved language
        applyLanguage(LanguagePref.getLang(this));

        spinnerLanguage.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (!languageInitDone) { languageInitDone = true; return; }
                String langCode = (position == 1) ? "hi" : (position == 2) ? "gu" : "en";
                LanguagePref.setLang(RegisterActivity.this, langCode);
                applyLanguage(langCode);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });

        btnUploadPhoto.setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        // Fetch categories -> populate chips, then re-apply saved selections if any
        fetchCategories();

        tvGoToLogin.setOnClickListener(v -> {
            if (navInFlight.getAndSet(true)) return;
            v.setEnabled(false);
            startActivity(new Intent(this, LoginActivity.class));
            v.postDelayed(() -> {
                v.setEnabled(true);
                navInFlight.set(false);
            }, 600);
            finish();
        });

        // Phone field: limit to 10 digits
        etPhone.setFilters(new InputFilter[]{ new InputFilter.LengthFilter(10) });

        // --- Setup State/City dropdowns ---
        setupStateCityDropdowns();

        // Restore saved state/city text
        if (!TextUtils.isEmpty(selectedState)) etState.setText(selectedState);
        if (!TextUtils.isEmpty(selectedCity))  etCity.setText(selectedCity);

        btnRegister.setOnClickListener(v -> {
            if (registerInFlight.getAndSet(true)) return;

            String name  = safe(etName);
            String phone = safe(etPhone);
            String state = safe(etState);
            String city  = safe(etCity);
            String langCode = LanguagePref.getLang(this);

            if (!isValidName(name)) { setError(etName, tr("Enter valid name")); resetRegisterBtn(); return; }
            if (!isValidPhone(phone)) { setError(etPhone, tr("Enter valid 10-digit number")); resetRegisterBtn(); return; }
            if (TextUtils.isEmpty(state)) { setError(etState, tr("Fill all details")); resetRegisterBtn(); return; }
            if (TextUtils.isEmpty(city))  { setError(etCity, tr("Fill all details")); resetRegisterBtn(); return; }

            // Validate that city belongs to selected state
            List<String> cities = STATE_CITY_MAP.get(state);
            if (cities == null || !cities.contains(city)) {
                setError(etCity, tr("Select a valid city/village"));
                resetRegisterBtn();
                return;
            }

            if (selectedVehicles.isEmpty()) { toast(tr("Select a Vehicle Type")); resetRegisterBtn(); return; }
            if (selectedSkills.isEmpty())   { toast(tr("Select at least one Skill")); resetRegisterBtn(); return; }

            btnRegister.setEnabled(false);
            btnRegister.setText(tr("Processing..."));

            String vehiclesCsv = joinCsv(selectedVehicles);
            String skillsCsv   = joinCsv(selectedSkills);
            String tokenForNow = (fcmToken == null) ? "" : fcmToken;

            registerCall = apiInterface.registerMechanic(
                    "register",
                    phone,
                    name,
                    tokenForNow,
                    skillsCsv,
                    vehiclesCsv,
                    langCode,
                    state,
                    city,
                    profileImageBase64
            );

            registerCall.enqueue(new Callback<JsonObject>() {
                @Override
                public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                    registerInFlight.set(false);
                    btnRegister.setEnabled(true);
                    btnRegister.setText(tr("Register"));

                    if (response.isSuccessful() && response.body() != null) {
                        JsonObject body = response.body();
                        if (getBool(body, "success", false)) {
                            showOtpSheet(phone);
                        } else {
                            String msg = getString(body, "message", tr("Network Error"));
                            toast(msg);
                        }
                    } else {
                        toast(tr("Network Error"));
                    }
                }

                @Override
                public void onFailure(Call<JsonObject> call, Throwable t) {
                    registerInFlight.set(false);
                    btnRegister.setEnabled(true);
                    btnRegister.setText(tr("Register"));
                    toast(tr("Network Error"));
                }
            });
        });
    }

    /* -------------------- State/City dropdown wiring -------------------- */

    private void setupStateCityDropdowns() {
        // Make fields non-editable & clickable to show dropdown
        makeDropdownField(etState);
        makeDropdownField(etCity);

        // State popup
        statePopup = new ListPopupWindow(this);
        statePopup.setModal(true);
        statePopup.setAnchorView(etState);
        statePopup.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, STATES));
        statePopup.setOnItemClickListener((parent, view, position, id) -> {
            selectedState = STATES.get(position);
            etState.setText(selectedState);
            // Reset city when state changes
            selectedCity = "";
            etCity.setText("");
            // Prepare city popup with corresponding list
            List<String> cities = STATE_CITY_MAP.get(selectedState);
            if (cities == null) cities = new ArrayList<>();
            cityPopup.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, cities));
            statePopup.dismiss();
        });

        // City popup (depends on selected state)
        cityPopup = new ListPopupWindow(this);
        cityPopup.setModal(true);
        cityPopup.setAnchorView(etCity);
        // initial empty adapter
        cityPopup.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>()));
        cityPopup.setOnItemClickListener((parent, view, position, id) -> {
            List<String> list = STATE_CITY_MAP.get(selectedState);
            if (list != null && position >= 0 && position < list.size()) {
                selectedCity = list.get(position);
                etCity.setText(selectedCity);
            }
            cityPopup.dismiss();
        });

        etState.setOnClickListener(v -> {
            hideKeyboard(v);
            statePopup.setWidth(etState.getWidth());
            statePopup.show();
        });
        etState.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                hideKeyboard(v);
                statePopup.setWidth(etState.getWidth());
                statePopup.show();
            }
        });

        etCity.setOnClickListener(v -> {
            hideKeyboard(v);
            if (TextUtils.isEmpty(selectedState)) {
                toast(tr("Select State first"));
                return;
            }
            cityPopup.setWidth(etCity.getWidth());
            cityPopup.show();
        });
        etCity.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                hideKeyboard(v);
                if (TextUtils.isEmpty(selectedState)) {
                    toast(tr("Select State first"));
                    return;
                }
                cityPopup.setWidth(etCity.getWidth());
                cityPopup.show();
            }
        });
    }

    private void makeDropdownField(EditText et) {
        et.setKeyListener(null);       // non-typable
        et.setFocusable(true);
        et.setFocusableInTouchMode(true);
        et.setClickable(true);
        et.setLongClickable(false);
    }

    /* -------------------- Spinner & Language -------------------- */

    private void setSpinnerSelection(String lang) {
        int pos = 0;
        if ("hi".equals(lang)) pos = 1;
        else if ("gu".equals(lang)) pos = 2;
        spinnerLanguage.setSelection(pos, false);
    }

    private void captureBaseUiNodesOnce() {
        if (baseCaptured) return;
        View root = findViewById(android.R.id.content);
        collectUiNodes(root);
        baseCaptured = true;
    }

    private void collectUiNodes(View v) {
        if (v instanceof Chip) return;

        if (v instanceof TextInputLayout) {
            TextInputLayout til = (TextInputLayout) v;
            CharSequence hint = til.getHint();
            if (!TextUtils.isEmpty(hint)) {
                uiNodes.add(new HintNode(til, hint.toString()));
            }
        }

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
        for (UiNode n : uiNodes) n.apply(n.baseText);

        if ("en".equals(langCode)) return;

        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (UiNode n : uiNodes) unique.add(n.baseText);

        // Extra phrases used in code (include dropdown-related)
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
        unique.add("Enter valid name");
        unique.add("Enter valid 10-digit number");
        unique.add("Verify");
        unique.add("Select State first");
        unique.add("Select a valid city/village");

        List<String> q = new ArrayList<>(unique);

        JsonObject body = new JsonObject();
        body.addProperty("target", langCode);

        JsonArray arr = new JsonArray();
        for (String s : q) arr.add(s);
        body.add("q", arr);

        translateCall = apiInterface.translateUi(body);
        translateCall.enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (!response.isSuccessful() || response.body() == null) return;

                JsonObject b = response.body();
                if (!getBool(b, "success", false) || !b.has("translations")) return;

                JsonArray trArr = b.getAsJsonArray("translations");
                if (trArr.size() != q.size()) return;

                translationMap.clear();
                for (int i = 0; i < q.size(); i++) {
                    String en = q.get(i);
                    String translatedHtml = trArr.get(i).getAsString();
                    String translated = HtmlCompat.fromHtml(translatedHtml, HtmlCompat.FROM_HTML_MODE_LEGACY).toString();
                    translationMap.put(en, translated);
                }

                for (UiNode n : uiNodes) n.apply(tr(n.baseText));

                if (btnRegister.getText() != null && "Processing...".contentEquals(btnRegister.getText())) {
                    btnRegister.setText(tr("Processing..."));
                }
            }

            @Override public void onFailure(Call<JsonObject> call, Throwable t) { }
        });
    }

    private String tr(String english) {
        String v = translationMap.get(english);
        return (v == null || v.trim().isEmpty()) ? english : v;
    }

    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); }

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

    /* -------------------- Categories / Chips -------------------- */

    private void fetchCategories() {
        metaCall = apiInterface.getMetaData();
        metaCall.enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    serverData = response.body().getAsJsonArray("data");
                    populateVehicles();
                } else {
                    toast(tr("Failed to load categories"));
                }
            }
            @Override public void onFailure(Call<JsonObject> call, Throwable t) {
                toast(tr("Failed to load categories"));
            }
        });
    }

    private void populateVehicles() {
        chipGroupVehicle.removeAllViews();
        vehicleServicesMap.clear();

        for (JsonElement element : serverData) {
            JsonObject cat = element.getAsJsonObject();
            String name = getString(cat, "name", "");
            if (TextUtils.isEmpty(name)) continue;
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

            // Re-check if previously selected
            chip.setChecked(selectedVehicles.contains(name));

            chipGroupVehicle.addView(chip);
        }

        // Build skills after vehicles are there
        rebuildSkillsFromSelectedVehicles();
    }

    private void rebuildSkillsFromSelectedVehicles() {
        List<String> oldSelected = new ArrayList<>(selectedSkills);
        Set<String> unionSkills = new LinkedHashSet<>();

        for (String v : selectedVehicles) {
            JsonArray services = vehicleServicesMap.get(v);
            if (services == null) continue;
            for (JsonElement s : services) {
                JsonObject serviceObj = s.getAsJsonObject();
                String serviceName = getString(serviceObj, "name", "");
                if (!TextUtils.isEmpty(serviceName)) unionSkills.add(serviceName);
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
            if (shouldCheck && !selectedSkills.contains(skillName)) selectedSkills.add(skillName);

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

    /* -------------------- Register / OTP -------------------- */

    private void showOtpSheet(String phone) {
        // Dismiss any existing
        if (otpSheet != null && otpSheet.isShowing()) otpSheet.dismiss();

        otpSheet = new BottomSheetDialog(this);
        otpSheet.setContentView(R.layout.bottom_sheet_otp);

        // Allow back button to dismiss; but block outside-tap
        otpSheet.setCancelable(true);
        otpSheet.setCanceledOnTouchOutside(false);

        EditText etOtp = otpSheet.findViewById(R.id.etOtpInput);
        View verifyView = otpSheet.findViewById(R.id.btnVerifyOtp);
        Button btnVerify = (verifyView instanceof Button) ? (Button) verifyView : null;

        if (etOtp == null || btnVerify == null) {
            toast(tr("Network Error"));
            return;
        }

        // OTP field rules
        etOtp.setFilters(new InputFilter[]{ new InputFilter.LengthFilter(6) });
        btnVerify.setEnabled(false);

        etOtp.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                btnVerify.setEnabled(s != null && s.length() == 6 && !otpInFlight.get());
            }
        });

        etOtp.setImeOptions(EditorInfo.IME_ACTION_DONE);
        etOtp.setOnEditorActionListener((v, actionId, event) -> {
            if (v.getText() != null && v.getText().length() == 6 && btnVerify.isEnabled()) {
                startOtpVerify(phone, v.getText().toString(), otpSheet, btnVerify);
                return true;
            }
            return false;
        });

        // Debounced Verify
        btnVerify.setOnClickListener(v -> {
            if (otpInFlight.get()) return;
            String code = (etOtp.getText() == null) ? "" : etOtp.getText().toString().trim();
            if (code.length() != 6) { etOtp.setError(tr("Wrong OTP")); return; }
            startOtpVerify(phone, code, otpSheet, btnVerify);
        });

        // Back button behavior: dismiss any time unless a verify call is in-flight
        otpSheet.setOnKeyListener((dialog, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                if (otpInFlight.get()) return true; // block back while verifying
                if (verifyCall != null) verifyCall.cancel();
                dialog.dismiss();
                return true;
            }
            return false;
        });

        otpSheet.setOnDismissListener(d -> {
            // Reset state if user backed out
            if (verifyCall != null) verifyCall.cancel();
            otpInFlight.set(false);
        });

        otpSheet.show();
    }

    private void startOtpVerify(String phone, String otp, BottomSheetDialog sheet, Button btnVerify) {
        otpInFlight.set(true);
        btnVerify.setEnabled(false);
        btnVerify.setText(tr("Processing..."));

        verifyCall = apiInterface.verifyOtp(phone, otp);
        verifyCall.enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                otpInFlight.set(false);
                btnVerify.setText(tr("Verify"));
                btnVerify.setEnabled(true);

                if (response.isSuccessful() && response.body() != null) {
                    JsonObject body = response.body();
                    if (getBool(body, "success", false)) {
                        String mechId = getString(body, "mech_id", null);
                        if (!TextUtils.isEmpty(mechId)) {
                            sessionManager.createLoginSession(mechId);
                            sheet.dismiss();
                            startActivity(new Intent(RegisterActivity.this, MainActivity.class));
                            finishAffinity();
                        } else {
                            toast(tr("Network Error"));
                        }
                    } else {
                        toast(tr("Wrong OTP"));
                    }
                } else {
                    toast(tr("Network Error"));
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                otpInFlight.set(false);
                btnVerify.setText(tr("Verify"));
                btnVerify.setEnabled(true);
                toast(tr("Network Error"));
            }
        });
    }

    /* -------------------- Helpers -------------------- */

    private void resetRegisterBtn() {
        registerInFlight.set(false);
        btnRegister.setEnabled(true);
        btnRegister.setText(tr("Register"));
    }

    private void setError(EditText et, String msg) {
        // Show near-field error using parent TextInputLayout if present
        View parent = (View) et.getParent();
        if (parent instanceof TextInputLayout) {
            ((TextInputLayout) parent).setError(msg);
            et.postDelayed(() -> ((TextInputLayout) parent).setError(null), 2000);
        } else {
            et.setError(msg);
        }
    }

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

    private String readUriAsBase64Compressed(Uri uri) {
        try {
            // First decode bounds
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream is1 = getContentResolver().openInputStream(uri)) {
                android.graphics.BitmapFactory.decodeStream(is1, null, o);
            }
            int maxDim = Math.max(o.outWidth, o.outHeight);
            int inSample = 1;
            while (maxDim / inSample > 1024) inSample *= 2;

            android.graphics.BitmapFactory.Options o2 = new android.graphics.BitmapFactory.Options();
            o2.inSampleSize = inSample;
            android.graphics.Bitmap bmp;
            try (InputStream is2 = getContentResolver().openInputStream(uri)) {
                bmp = android.graphics.BitmapFactory.decodeStream(is2, null, o2);
            }
            if (bmp == null) return "";

            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, bos);
            byte[] bytes = bos.toByteArray();
            return Base64.encodeToString(bytes, Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

    private boolean isValidPhone(String p) { return p != null && p.matches("^[6-9]\\d{9}$"); }
    private boolean isValidName(String n)   { return n != null && n.trim().length() >= 3; }

    private String safe(EditText et) {
        return (et == null || et.getText() == null) ? "" : et.getText().toString().trim();
    }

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

    private void hideKeyboard(View v) {
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        } catch (Exception ignore) {}
    }

    /* -------------------- State & Lifecycle -------------------- */

    @Override
    protected void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putStringArrayList(STATE_SELECTED_VEHICLES, new ArrayList<>(selectedVehicles));
        out.putStringArrayList(STATE_SELECTED_SKILLS,   new ArrayList<>(selectedSkills));
        out.putString(STATE_PROFILE_BASE64, profileImageBase64);
        out.putString(STATE_KEY_STATE, safe(etState));
        out.putString(STATE_KEY_CITY,  safe(etCity));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (registerCall != null)  registerCall.cancel();
        if (metaCall != null)      metaCall.cancel();
        if (translateCall != null) translateCall.cancel();
        if (verifyCall != null)    verifyCall.cancel();
        if (otpSheet != null && otpSheet.isShowing()) otpSheet.dismiss();

        if (statePopup != null) statePopup.dismiss();
        if (cityPopup  != null) cityPopup.dismiss();
    }
}
