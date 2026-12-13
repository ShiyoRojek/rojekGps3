package com.example.rojekgps2;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class HttpRequest {

    public static String executeGet(String targetURL) throws Exception {

        URL url = new URL(targetURL);

        HttpURLConnection connection =
                (HttpURLConnection) url.openConnection();

        try {

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);

            int code = connection.getResponseCode();

            if (code != 200) {
                throw new Exception("HTTP error: " + code);
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            connection.getInputStream()))) {

                StringBuilder response = new StringBuilder();

                String line;

                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }

                return response.toString();
            }

        } finally {
            connection.disconnect();
        }
    }
}