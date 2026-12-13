package com.example.rojekgps2;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

public class MyWeather extends AppCompatActivity {

    private final String MY_API = "c8c49684f49ec5e6f276e0b0b917d4a6";

    private TextView city;
    private TextView temperature;
    private TextView description;
    private TextView feelsLike;
    private TextView humidity;
    private TextView pressure;
    private TextView wind;
    private TextView weatherStatus;

    private double latitude;
    private double longitude;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_weather);

        city = findViewById(R.id.city);
        temperature = findViewById(R.id.temperature);
        description = findViewById(R.id.description);
        feelsLike = findViewById(R.id.feelsLike);
        humidity = findViewById(R.id.humidity);
        pressure = findViewById(R.id.pressure);
        wind = findViewById(R.id.wind);
        weatherStatus = findViewById(R.id.weatherStatus);

        latitude = getIntent().getDoubleExtra("latitude", 0);
        longitude = getIntent().getDoubleExtra("longitude", 0);

        loadWeather();
    }

    private void loadWeather() {

        weatherStatus.setText("Loading weather...");

        new Thread(() -> {

            try {

                String url =
                        "https://api.openweathermap.org/data/2.5/weather"
                                + "?lat=" + latitude
                                + "&lon=" + longitude
                                + "&units=metric"
                                + "&appid=" + MY_API;

                String response = HttpRequest.executeGet(url);

                JSONObject json = new JSONObject(response);

                JSONObject main = json.getJSONObject("main");
                JSONObject sys = json.getJSONObject("sys");
                JSONObject windData = json.getJSONObject("wind");

                JSONObject weather =
                        json.getJSONArray("weather")
                                .getJSONObject(0);

                String cityName = json.getString("name");
                String country = sys.getString("country");

                double temp = main.getDouble("temp");
                double feels = main.getDouble("feels_like");

                int hum = main.getInt("humidity");
                int pres = main.getInt("pressure");

                double windSpeed = windData.getDouble("speed");

                String weatherDescription =
                        weather.getString("description");

                runOnUiThread(() -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    city.setText(cityName + ", " + country);

                    temperature.setText(temp + " °C");

                    description.setText(weatherDescription);

                    feelsLike.setText("Feels like: " + feels + " °C");

                    humidity.setText("Humidity: " + hum + "%");

                    pressure.setText("Pressure: " + pres + " hPa");

                    wind.setText("Wind: " + windSpeed + " m/s");

                    weatherStatus.setText("Weather updated");
                });

            } catch (Exception e) {

                runOnUiThread(() -> {

                    if (!isFinishing() && !isDestroyed()) {
                        weatherStatus.setText(
                                "Error: " + e.getMessage());
                    }
                });
            }

        }).start();
    }
}