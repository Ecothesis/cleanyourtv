package com.gathin.tvhome;

import android.app.Dialog;
import android.content.SharedPreferences;
import android.location.LocationManager;
import android.os.CancellationSignal;
import android.widget.Button;
import android.view.View;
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
        Button nearby = new Button(activity);
        nearby.setText("Use my approximate location");
        nearby.setOnFocusChangeListener((v, focused) -> {
            if (focused) speak.accept("Use my approximate location. Press OK, or move down to search.");
        });
        rows.addView(nearby);
        Button city = new Button(activity);
        city.setText("Search by town or city");
        rows.addView(city);
        LinearLayout keyboard = new LinearLayout(activity);
        keyboard.setOrientation(LinearLayout.VERTICAL);
        keyboard.setVisibility(View.GONE);
        rows.addView(keyboard);
        TextView typed = new TextView(activity);
        typed.setTextSize(22);
        typed.setSingleLine();
        keyboard.addView(typed);
        Button search = new Button(activity);
        search.setText("Search");
        StringBuilder queryText = new StringBuilder();
        Button firstKey = null;
        for (String letters : new String[]{"ABCDEFG", "HIJKLMN", "OPQRSTU", "VWXYZ -", "1234567890"}) {
            LinearLayout line = new LinearLayout(activity);
            keyboard.addView(line);
            for (char letter : letters.toCharArray()) {
                Button key = new Button(activity);
                String label = letter == ' ' ? "Space" : letter == '-' ? "Hyphen" : String.valueOf(letter);
                key.setText(letter == ' ' ? "␣" : String.valueOf(letter));
                key.setContentDescription(label);
                key.setTextSize(18);
                key.setPadding(0, 0, 0, 0);
                key.setMinimumWidth(0);
                key.setMinWidth(0);
                key.setOnFocusChangeListener((v, focused) -> {
                    if (focused) speak.accept(label);
                });
                key.setOnClickListener(v -> {
                    if (queryText.length() >= 60) return;
                    queryText.append(letter);
                    typed.setText(queryText);
                    speak.accept(label + " entered");
                });
                line.addView(key, new LinearLayout.LayoutParams(0, padding * 3, 1));
                if (firstKey == null) firstKey = key;
            }
        }
        LinearLayout controls = new LinearLayout(activity);
        keyboard.addView(controls);
        Button delete = new Button(activity);
        delete.setText("Delete");
        Button read = new Button(activity);
        read.setText("Read back");
        for (Button button : new Button[]{delete, read, search}) {
            controls.addView(button, new LinearLayout.LayoutParams(0, padding * 3, 1));
            button.setOnFocusChangeListener((v, focused) -> {
                if (focused) speak.accept(button.getText().toString());
            });
        }
        delete.setOnClickListener(v -> {
            if (queryText.length() == 0) {
                speak.accept("Nothing to delete");
                return;
            }
            char removed = queryText.charAt(queryText.length() - 1);
            queryText.setLength(queryText.length() - 1);
            typed.setText(queryText);
            speak.accept("Deleted " + (removed == ' ' ? "space" : removed));
        });
        read.setOnClickListener(v -> speak.accept(queryText.length() == 0 ? "Nothing entered"
                : queryText.toString().replaceAll("(.)", "$1, ")));
        Button start = firstKey;
        city.setOnFocusChangeListener((v, focused) -> {
            if (focused) speak.accept("Search by town or city. Press OK for the spoken keyboard.");
        });
        city.setOnClickListener(v -> {
            keyboard.setVisibility(View.VISIBLE);
            start.requestFocus();
        });
        TextView message = new TextView(activity);
        message.setTextSize(18);
        rows.addView(message);
        LinearLayout results = new LinearLayout(activity);
        results.setOrientation(LinearLayout.VERTICAL);
        rows.addView(results);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(rows);
        dialog.setContentView(scroll);
        CancellationSignal cancellation = new CancellationSignal();
        dialog.setOnDismissListener(d -> {
            cancellation.cancel();
            activity.stopWeatherSpeech();
        });
        nearby.setOnClickListener(v -> {
            String notice = activity.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED
                    ? "Finding your approximate location"
                    : "Allow approximate location. Choose While using the app, or move down once for Only this time.";
            message.setText(notice);
            speak.accept(notice);
            activity.requestWeatherLocation(() -> {
                if (!dialog.isShowing()) return;
                LocationManager manager = activity.getSystemService(LocationManager.class);
                Runnable unavailable = () -> {
                    if (!dialog.isShowing()) return;
                    String error = "Location unavailable. Move down to search for a town or city.";
                    message.setText(error);
                    speak.accept(error);
                };
                if (activity.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED
                        || !manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    unavailable.run();
                    return;
                }
                message.setText("Finding your approximate location…");
                try {
                    manager.getCurrentLocation(LocationManager.NETWORK_PROVIDER, cancellation,
                            activity.getMainExecutor(), fix -> {
                        if (!dialog.isShowing()) return;
                        if (fix == null) {
                            unavailable.run();
                            return;
                        }
                        // Round to roughly a kilometre before storing or requesting a forecast.
                        LocalWeather place = new LocalWeather("Nearby",
                                Math.round(fix.getLatitude() * 100.0) / 100.0,
                                Math.round(fix.getLongitude() * 100.0) / 100.0);
                        dialog.dismiss();
                        select.accept(place);
                    });
                } catch (SecurityException | IllegalArgumentException error) {
                    unavailable.run();
                }
            });
        });
        search.setOnClickListener(v -> {
            String query = queryText.toString().trim();
            if (query.matches("[0-9]+")) {
                String hint = "Please enter a town or city name instead of a postcode.";
                message.setText(hint);
                speak.accept(hint);
                return;
            }
            if (query.length() < 2) {
                speak.accept("Enter at least two letters.");
                start.requestFocus();
                return;
            }
            results.removeAllViews();
            search.setEnabled(false);
            city.setEnabled(false);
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
                    city.setEnabled(true);
                    if (places == null || places.length() == 0) {
                        String error = places == null ? "Search unavailable. Check your internet connection."
                                : "No matching places. Try another town.";
                        message.setText(error);
                        speak.accept(error);
                        return;
                    }
                    keyboard.setVisibility(View.GONE);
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
        dialog.show();
        dialog.getWindow().setLayout(padding * 36, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        nearby.requestFocus();
        speak.accept("Use my approximate location. Press OK, or move down to search.");
    }
}
