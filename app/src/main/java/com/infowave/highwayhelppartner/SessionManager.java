package com.infowave.highwayhelppartner;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionManager {
    private SharedPreferences pref;
    private SharedPreferences.Editor editor;
    private Context context;

    // Shared Preferences Mode
    int PRIVATE_MODE = 0;

    // Shared Preferences File Name
    private static final String PREF_NAME = "MechanicSession";

    // Keys
    private static final String KEY_IS_LOGGED_IN = "isLoggedIn";
    private static final String KEY_MECH_ID = "mechId";
    private static final String KEY_PHONE = "phone";

    public SessionManager(Context context) {
        this.context = context;
        pref = context.getSharedPreferences(PREF_NAME, PRIVATE_MODE);
        editor = pref.edit();
    }

    // Login Session Create Karna
    public void createLoginSession(String mechId) {
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putString(KEY_MECH_ID, mechId);
        editor.apply(); // commit() se behtar hai apply() background ke liye
    }

    // Check karna ki Login hai ya nahi
    public boolean isLoggedIn() {
        return pref.getBoolean(KEY_IS_LOGGED_IN, false);
    }

    // Mechanic ID Lena
    public String getMechId() {
        return pref.getString(KEY_MECH_ID, null);
    }

    // Logout Karna
    public void logoutUser() {
        editor.clear();
        editor.apply();
    }
}
