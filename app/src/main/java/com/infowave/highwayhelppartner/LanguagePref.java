package com.infowave.highwayhelppartner;

import android.content.Context;
import android.content.SharedPreferences;

public class LanguagePref {
    private static final String PREF = "app_prefs";
    private static final String KEY_LANG = "lang_code";

    public static String getLang(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getString(KEY_LANG, "en");
    }

    public static void setLang(Context c, String lang) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit().putString(KEY_LANG, lang).apply();
    }
}
