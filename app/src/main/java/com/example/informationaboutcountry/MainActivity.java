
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

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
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

    private CountryApi countryApi = new CountryApi(); // Klasa odpowiedzialna za komunikację z API.

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor(); // Wykonywanie zapytań w tle.

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper()); // Aktualizacja interfejsu w głównym wątku.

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
            "PL", "DE", "FR", "GB", "IT", "ES", "CZ",
            "SK", "UA", "US", "CA", "JP", "CN", "AU"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);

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

        przyciskData.setText(formatujDate(wybranaData));

        przyciskData.setOnClickListener(v -> pokazDatePicker());
        przyciskSprawdz.setOnClickListener(v -> sprawdzWschodIZachod());
    }

    private void ustawKraje() {

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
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

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,

                (view, year, month, dayOfMonth) -> {

                    wybranaData = String.format(
                            Locale.US,
                            "%04d-%02d-%02d",
                            year,
                            month + 1,
                            dayOfMonth
                    );

                    przyciskData.setText(formatujDate(wybranaData));
                },

                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );

        datePickerDialog.show();
    }

    private void sprawdzWschodIZachod() {

        String miasto = wybierzMiasto.getText().toString().trim();

        if (miasto.isEmpty()) {
            wybierzMiasto.setError("Wpisz miasto");
            wybierzMiasto.requestFocus();
            return;
        }

        int pozycjaKraju = wybierzKraj.getSelectedItemPosition();
        String kodKraju = kodyKrajow[pozycjaKraju];
        String dataDoSprawdzenia = wybranaData;

        przyciskSprawdz.setEnabled(false);
        lokalizacja.setText("Pobieranie danych...");

        executor.execute(() -> { // Zapytania do API są wykonywane w osobnym wątku.

            try {

                CountryApi.LocationData location =
                        countryApi.znajdzMiasto(miasto, kodKraju);

                if (location == null) {

                    mainHandler.post(() -> {

                        przyciskSprawdz.setEnabled(true);
                        lokalizacja.setText("Nie znaleziono miasta");

                        Toast.makeText(
                                MainActivity.this,
                                "Nie znaleziono podanego miasta",
                                Toast.LENGTH_SHORT
                        ).show();
                    });

                    return;
                }

                CountryApi.SunData sunData =
                        countryApi.pobierzSlonce(
                                location.latitude,
                                location.longitude,
                                dataDoSprawdzenia
                        );

                mainHandler.post(() -> { // Wyświetlanie wyników w głównym wątku.

                    wschodSlonca.setText(sunData.wschod);
                    zachodSlonca.setText(sunData.zachod);

                    dlugoscDnia.setText(
                            obliczDlugoscDnia(
                                    sunData.wschod,
                                    sunData.zachod
                            )
                    );

                    lokalizacja.setText(
                            location.name + ", " + location.country
                    );

                    przyciskSprawdz.setEnabled(true);
                });

            } catch (Exception e) {

                mainHandler.post(() -> {

                    przyciskSprawdz.setEnabled(true);
                    lokalizacja.setText("Błąd połączenia z API");

                    Toast.makeText(
                            MainActivity.this,
                            "Nie udało się pobrać danych",
                            Toast.LENGTH_SHORT
                    ).show();
                });
            }
        });
    }

    private String obliczDlugoscDnia(String wschod, String zachod) { // Obliczanie długości dnia.

        try {

            String[] sunrise = wschod.split(":");
            String[] sunset = zachod.split(":");

            int sunriseMinutes =
                    Integer.parseInt(sunrise[0]) * 60
                            + Integer.parseInt(sunrise[1]);

            int sunsetMinutes =
                    Integer.parseInt(sunset[0]) * 60
                            + Integer.parseInt(sunset[1]);

            int roznica = sunsetMinutes - sunriseMinutes;

            int godziny = roznica / 60;
            int minuty = roznica % 60;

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

    private String formatujDate(String data) {

        try {

            SimpleDateFormat input = new SimpleDateFormat(
                    "yyyy-MM-dd",
                    Locale.US
            );

            SimpleDateFormat output = new SimpleDateFormat(
                    "dd.MM.yyyy",
                    Locale.getDefault()
            );

            Date date = input.parse(data);

            return output.format(date);

        } catch (Exception e) {
            return data;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        executor.shutdownNow();
        mainHandler.removeCallbacksAndMessages(null);
    }
}