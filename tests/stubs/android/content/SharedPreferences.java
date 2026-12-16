package android.content;

/** Minimal JVM test stub (compile-only — S1 Kotlin wave: Features rides Theme.prefs). */
public interface SharedPreferences {
    String getString(String key, String defValue);
    boolean getBoolean(String key, boolean defValue);
    int getInt(String key, int defValue);
    Editor edit();

    interface Editor {
        Editor putString(String key, String value);
        Editor putBoolean(String key, boolean value);
        Editor putInt(String key, int value);
        void apply();
    }
}
