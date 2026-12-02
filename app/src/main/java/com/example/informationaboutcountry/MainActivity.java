package com.example.informationaboutcountry;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private EditText wybierzMiasto;
    private Spinner wybierzKraj;
    private Button przyciskData;
    private Button przyciskSprawdz;
    private TextView wschodSlonca;
    private TextView zachodSlonca;
    private TextView dlugoscDnia;
    private TextView lokalizacja;
    private String wybranaData;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    // ===== KRAJE =====

    private final String[] nazwyKrajow = {
            "Polska",
            "Niemcy",
            "Francja",
            "Wielka Brytania",
            "Włochy",
            "Hiszpania",
            "Czechy",
            "Słowacja",
            "Ukraina",
            "USA",
            "Kanada",
            "Japonia",
            "Chiny",
            "Australia"
    };

    private final String[] kodyKrajow = {
            "PL",
            "DE",
            "FR",
            "GB",
            "IT",
            "ES",
            "CZ",
            "SK",
            "UA",
            "US",
            "CA",
            "JP",
            "CN",
            "AU"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);

        // ===== PODPIĘCIE ELEMENTÓW Z XML =====

        wybierzMiasto = findViewById(R.id.wybierzMiasto);
        wybierzKraj = findViewById(R.id.wybierzKraj);
        przyciskData = findViewById(R.id.przyciskData);
        przyciskSprawdz = findViewById(R.id.przyciskSprawdz);

        wschodSlonca = findViewById(R.id.wschodSlonca);
        zachodSlonca = findViewById(R.id.zachodSlonca);
        dlugoscDnia = findViewById(R.id.dlugoscDnia);
        lokalizacja = findViewById(R.id.lokalizacja);

        ustawKraje();

        Calendar calendar = Calendar.getInstance();

        wybranaData = String.format(
                Locale.US,
                "%04d-%02d-%02d",
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH) + 1,
                calendar.get(Calendar.DAY_OF_MONTH)
        );

        przyciskData.setText(
                formatujDate(wybranaData)
        );

        przyciskData.setOnClickListener(v ->
                pokazDatePicker()
        );

        przyciskSprawdz.setOnClickListener(v ->
                sprawdzWschodIZachod()
        );
    }

    private void ustawKraje() {

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        nazwyKrajow
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        wybierzKraj.setAdapter(adapter);
    }

    private void pokazDatePicker() {

        Calendar calendar = Calendar.getInstance();

        DatePickerDialog datePickerDialog =
                new DatePickerDialog(
                        this,

                        (view, year, month, dayOfMonth) -> {

                            wybranaData = String.format(
                                    Locale.US,
                                    "%04d-%02d-%02d",
                                    year,
                                    month + 1,
                                    dayOfMonth
                            );

                            przyciskData.setText(
                                    formatujDate(wybranaData)
                            );
                        },

                        calendar.get(Calendar.YEAR),
                        calendar.get(Calendar.MONTH),
                        calendar.get(Calendar.DAY_OF_MONTH)
                );

        datePickerDialog.show();
    }

    private void sprawdzWschodIZachod() {

        String miasto =
                wybierzMiasto.getText().toString().trim();

        if (miasto.isEmpty()) {

            wybierzMiasto.setError(
                    "Wpisz miasto"
            );

            wybierzMiasto.requestFocus();

            return;
        }

        int pozycjaKraju =
                wybierzKraj.getSelectedItemPosition();

        String kodKraju =
                kodyKrajow[pozycjaKraju];

        przyciskSprawdz.setEnabled(false);

        lokalizacja.setText("Pobieranie danych...");

        executor.execute(() -> {

            try {

                LocationData location =
                        znajdzMiasto(
                                miasto,
                                kodKraju
                        );

                if (location == null) {

                    mainHandler.post(() -> {

                        przyciskSprawdz.setEnabled(true);

                        lokalizacja.setText(
                                "Nie znaleziono miasta"
                        );

                        Toast.makeText(
                                MainActivity.this,
                                "Nie znaleziono podanego miasta",
                                Toast.LENGTH_SHORT
                        ).show();
                    });

                    return;
                }

                SunData sunData =
                        pobierzSlonce(
                                location.latitude,
                                location.longitude,
                                wybranaData
                        );

                mainHandler.post(() -> {

                    wschodSlonca.setText(
                            sunData.wschod
                    );

                    zachodSlonca.setText(
                            sunData.zachod
                    );

                    dlugoscDnia.setText(
                            obliczDlugoscDnia(
                                    sunData.wschod,
                                    sunData.zachod
                            )
                    );

                    lokalizacja.setText(
                            location.name
                                    + ", "
                                    + location.country
                    );

                    przyciskSprawdz.setEnabled(true);
                });

            } catch (Exception e) {

                mainHandler.post(() -> {

                    przyciskSprawdz.setEnabled(true);

                    lokalizacja.setText(
                            "Błąd połączenia z API"
                    );

                    Toast.makeText(
                            MainActivity.this,
                            "Nie udało się pobrać danych",
                            Toast.LENGTH_SHORT
                    ).show();
                });
            }
        });
    }
    private LocationData znajdzMiasto(
            String miasto,
            String kodKraju
    ) throws Exception {

        String encodedCity =
                URLEncoder.encode(
                        miasto,
                        StandardCharsets.UTF_8.toString()
                );

        String url =
                "https://geocoding-api.open-meteo.com/v1/search"
                        + "?name=" + encodedCity
                        + "&count=10"
                        + "&language=en"
                        + "&format=json";

        JSONObject response =
                wykonajGET(url);

        JSONArray results =
                response.optJSONArray("results");

        if (results == null ||
                results.length() == 0) {

            return null;
        }

        for (int i = 0;
             i < results.length();
             i++) {

            JSONObject result =
                    results.getJSONObject(i);

            String countryCode =
                    result.optString(
                            "country_code",
                            ""
                    );

            if (countryCode.equalsIgnoreCase(
                    kodKraju
            )) {

                return new LocationData(

                        result.optString(
                                "name",
                                miasto
                        ),

                        result.optString(
                                "country",
                                ""
                        ),

                        result.getDouble(
                                "latitude"
                        ),

                        result.getDouble(
                                "longitude"
                        )
                );
            }
        }

        return null;
    }

    private SunData pobierzSlonce(
            double latitude,
            double longitude,
            String data
    ) throws Exception {

        String url =
                "https://api.open-meteo.com/v1/forecast"
                        + "?latitude=" + latitude
                        + "&longitude=" + longitude
                        + "&daily=sunrise,sunset"
                        + "&timezone=auto"
                        + "&start_date=" + data
                        + "&end_date=" + data;

        JSONObject response =
                wykonajGET(url);

        JSONObject daily =
                response.getJSONObject("daily");

        JSONArray sunrise =
                daily.getJSONArray("sunrise");

        JSONArray sunset =
                daily.getJSONArray("sunset");

        String wschod =
                wyciagnijGodzine(
                        sunrise.getString(0)
                );

        String zachod =
                wyciagnijGodzine(
                        sunset.getString(0)
                );

        return new SunData(
                wschod,
                zachod
        );
    }

    private JSONObject wykonajGET(
            String urlString
    ) throws Exception {

        HttpURLConnection connection = null;

        try {

            URL url =
                    new URL(urlString);

            connection =
                    (HttpURLConnection)
                            url.openConnection();

            connection.setRequestMethod("GET");

            connection.setConnectTimeout(
                    10000
            );

            connection.setReadTimeout(
                    10000
            );

            connection.setRequestProperty(
                    "Accept",
                    "application/json"
            );

            int responseCode =
                    connection.getResponseCode();

            if (responseCode < 200 ||
                    responseCode >= 300) {

                throw new Exception(
                        "HTTP " + responseCode
                );
            }

            InputStream inputStream =
                    connection.getInputStream();

            BufferedReader reader =
                    new BufferedReader(
                            new InputStreamReader(
                                    inputStream,
                                    StandardCharsets.UTF_8
                            )
                    );

            StringBuilder result =
                    new StringBuilder();

            String line;

            while ((line =
                    reader.readLine()) != null) {

                result.append(line);
            }

            reader.close();

            return new JSONObject(
                    result.toString()
            );

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String wyciagnijGodzine(
            String dateTime
    ) {

        if (dateTime == null ||
                dateTime.length() < 16) {

            return "--:--";
        }

        return dateTime.substring(
                11,
                16
        );
    }

    private String obliczDlugoscDnia(
            String wschod,
            String zachod
    ) {

        try {

            String[] sunrise =
                    wschod.split(":");

            String[] sunset =
                    zachod.split(":");

            int sunriseMinutes =
                    Integer.parseInt(
                            sunrise[0]
                    ) * 60
                            +
                            Integer.parseInt(
                                    sunrise[1]
                            );

            int sunsetMinutes =
                    Integer.parseInt(
                            sunset[0]
                    ) * 60
                            +
                            Integer.parseInt(
                                    sunset[1]
                            );

            int roznica =
                    sunsetMinutes
                            - sunriseMinutes;

            int godziny =
                    roznica / 60;

            int minuty =
                    roznica % 60;

            return String.format(
                    Locale.getDefault(),
                    "%d godz. %02d min",
                    godziny,
                    minuty
            );

        } catch (Exception e) {

            return "-- godz. -- min";
        }
    }

    private String formatujDate(
            String data
    ) {

        try {

            SimpleDateFormat input =
                    new SimpleDateFormat(
                            "yyyy-MM-dd",
                            Locale.US
                    );

            SimpleDateFormat output =
                    new SimpleDateFormat(
                            "dd.MM.yyyy",
                            Locale.getDefault()
                    );

            Date date =
                    input.parse(data);

            return output.format(date);

        } catch (Exception e) {

            return data;
        }
    }

    @Override
    protected void onDestroy() {

        super.onDestroy();

        executor.shutdownNow();

        mainHandler.removeCallbacksAndMessages(
                null
        );
    }

    private static class LocationData {

        String name;
        String country;

        double latitude;
        double longitude;

        LocationData(
                String name,
                String country,
                double latitude,
                double longitude
        ) {

            this.name = name;
            this.country = country;

            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    private static class SunData {

        String wschod;
        String zachod;

        SunData(
                String wschod,
                String zachod
        ) {

            this.wschod = wschod;
            this.zachod = zachod;
        }
    }
}