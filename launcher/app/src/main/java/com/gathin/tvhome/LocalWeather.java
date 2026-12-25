package com.gathin.tvhome;

import android.app.Dialog;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Scanner;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

final class LocalWeather {
    final String name;
    final double latitude, longitude;

    private LocalWeather(String name, double latitude, double longitude) {
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    static LocalWeather load(SharedPreferences prefs) {
        if (!prefs.contains("weatherCity")) return null;
        return new LocalWeather(prefs.getString("weatherCity", ""),
                Double.longBitsToDouble(prefs.getLong("weatherLat", 0)),
                Double.longBitsToDouble(prefs.getLong("weatherLon", 0)));
    }

    void save(SharedPreferences prefs) {
        prefs.edit().putString("weatherCity", name)
                .putLong("weatherLat", Double.doubleToLongBits(latitude))
                .putLong("weatherLon", Double.doubleToLongBits(longitude)).apply();
    }

    private static JSONObject fetch(String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(7000);
        connection.setReadTimeout(7000);
        try (Scanner input = new Scanner(connection.getInputStream(), "UTF-8")) {
            return new JSONObject(input.useDelimiter("\\A").next());
        } finally {
            connection.disconnect();
        }
    }

    JSONObject forecast() throws Exception {
        return fetch("https://api.open-meteo.com/v1/forecast?latitude=" + latitude
                + "&longitude=" + longitude + "&current=temperature_2m,weather_code"
                + "&daily=temperature_2m_max,weather_code&forecast_days=2&timezone=auto");
    }

    static void choose(MainActivity activity, Consumer<String> speak, Consumer<LocalWeather> select) {
        Dialog dialog = new Dialog(activity);
        dialog.setTitle("Local weather");
        LinearLayout rows = new LinearLayout(activity);
        rows.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(activity.getResources().getDisplayMetrics().density * 16);
        rows.setPadding(padding, padding, padding, padding);
        EditText city = new EditText(activity);
        city.setHint("Town or city");
        city.setSingleLine();
        city.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        rows.addView(city);
        Button search = new Button(activity);
        search.setText("Search");
        rows.addView(search);
        TextView message = new TextView(activity);
        message.setTextSize(18);
        rows.addView(message);
        LinearLayout results = new LinearLayout(activity);
        results.setOrientation(LinearLayout.VERTICAL);
        rows.addView(results);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(rows);
        dialog.setContentView(scroll);
        dialog.setOnDismissListener(d -> activity.stopWeatherSpeech());
        city.setOnFocusChangeListener((v, focused) -> {
            if (focused) speak.accept("Enter a town or city, then choose Search.");
        });
        search.setOnFocusChangeListener((v, focused) -> {
            if (focused) speak.accept("Search");
        });
        search.setOnClickListener(v -> {
            String query = city.getText().toString().trim();
            if (query.length() < 2) {
                speak.accept("Enter at least two letters.");
                city.requestFocus();
                return;
            }
            results.removeAllViews();
            search.setEnabled(false);
            message.setText("Searching…");
            new Thread(() -> {
                JSONArray matches = null;
                try {
                    matches = fetch("https://geocoding-api.open-meteo.com/v1/search?count=8&language=en&name="
                            + android.net.Uri.encode(query)).optJSONArray("results");
                    if (matches == null) matches = new JSONArray();
                } catch (Exception ignored) {
                    // A failed lookup leaves the previous location intact.
                }
                final JSONArray places = matches;
                activity.runOnUiThread(() -> {
                    if (!dialog.isShowing() || activity.isDestroyed()) return;
                    search.setEnabled(true);
                    if (places == null || places.length() == 0) {
                        String error = places == null ? "Search unavailable. Check your internet connection."
                                : "No matching places. Try another town.";
                        message.setText(error);
                        speak.accept(error);
                        return;
                    }
                    message.setText("Choose a place");
                    for (int i = 0; i < places.length(); i++) {
                        JSONObject item = places.optJSONObject(i);
                        if (item == null || !item.has("latitude") || !item.has("longitude")) continue;
                        String name = item.optString("name");
                        String region = item.optString("admin1");
                        String label = name + (region.isEmpty() ? "" : ", " + region)
                                + ", " + item.optString("country");
                        LocalWeather place = new LocalWeather(name, item.optDouble("latitude"), item.optDouble("longitude"));
                        Button choice = new Button(activity);
                        choice.setText(label);
                        choice.setOnFocusChangeListener((button, focused) -> {
                            if (focused) speak.accept(label);
                        });
                        choice.setOnClickListener(button -> {
                            dialog.dismiss();
                            select.accept(place);
                        });
                        results.addView(choice);
                    }
                    if (results.getChildCount() > 0) results.getChildAt(0).requestFocus();
                });
            }).start();
        });
        city.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            search.requestFocus();
            search.performClick();
            return true;
        });
        dialog.show();
        dialog.getWindow().setLayout(padding * 27, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        city.requestFocus();
        speak.accept("Enter a town or city, then choose Search.");
    }
}
