
package com.example.informationaboutcountry;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class CountryApi {

    private static final String GEOCODING_URL =
            "https://geocoding-api.open-meteo.com/v1/search";

    private static final String FORECAST_URL =
            "https://api.open-meteo.com/v1/forecast";

    public LocationData znajdzMiasto(String miasto, String kodKraju) throws Exception {

        String encodedCity = URLEncoder.encode(
                miasto,
                StandardCharsets.UTF_8.toString()
        );

        String url = GEOCODING_URL
                + "?name=" + encodedCity
                + "&count=10"
                + "&language=en"
                + "&format=json";

        JSONObject response = wykonajGET(url);
        JSONArray results = response.optJSONArray("results");

        if (results == null || results.length() == 0) {
            return null;
        }

        for (int i = 0; i < results.length(); i++) {

            JSONObject result = results.getJSONObject(i);
            String countryCode = result.optString("country_code", "");

            if (countryCode.equalsIgnoreCase(kodKraju)) {
                return new LocationData(
                        result.optString("name", miasto),
                        result.optString("country", ""),
                        result.getDouble("latitude"),
                        result.getDouble("longitude")
                );
            }
        }

        return null;
    }

    public SunData pobierzSlonce(double latitude, double longitude, String data) throws Exception {

        String url = FORECAST_URL
                + "?latitude=" + latitude
                + "&longitude=" + longitude
                + "&daily=sunrise,sunset"
                + "&timezone=auto"
                + "&start_date=" + data
                + "&end_date=" + data;

        JSONObject response = wykonajGET(url);
        JSONObject daily = response.getJSONObject("daily");

        JSONArray sunrise = daily.getJSONArray("sunrise");
        JSONArray sunset = daily.getJSONArray("sunset");

        String wschod = wyciagnijGodzine(sunrise.getString(0));
        String zachod = wyciagnijGodzine(sunset.getString(0));

        return new SunData(wschod, zachod);
    }

    private JSONObject wykonajGET(String urlString) throws Exception { // Obsługa zapytań HTTP GET.

        HttpURLConnection connection = null;

        try {

            URL url = new URL(urlString);
            connection = (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("Accept", "application/json");

            int responseCode = connection.getResponseCode();

            if (responseCode < 200 || responseCode >= 300) {
                throw new Exception("HTTP " + responseCode);
            }

            InputStream inputStream = connection.getInputStream();

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(inputStream, StandardCharsets.UTF_8)
            );

            StringBuilder result = new StringBuilder();
            String line;

            while ((line = reader.readLine()) != null) {
                result.append(line);
            }

            reader.close();

            return new JSONObject(result.toString()); // Zamiana odpowiedzi serwera na JSON.

        } finally {

            if (connection != null) {
                connection.disconnect(); // Zamykanie połączenia z serwerem.
            }
        }
    }

    private String wyciagnijGodzine(String dateTime) {

        if (dateTime == null || dateTime.length() < 16) {
            return "--:--";
        }

        return dateTime.substring(11, 16);
    }

    public static class LocationData { // Dane lokalizacji znalezionego miasta.

        public String name;
        public String country;
        public double latitude;
        public double longitude;

        public LocationData(String name, String country, double latitude, double longitude) {
            this.name = name;
            this.country = country;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    public static class SunData { // Godziny wschodu i zachodu słońca.

        public String wschod;
        public String zachod;

        public SunData(String wschod, String zachod) {
            this.wschod = wschod;
            this.zachod = zachod;
        }
    }
}