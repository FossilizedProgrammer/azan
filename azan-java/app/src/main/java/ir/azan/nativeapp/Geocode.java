package ir.azan.nativeapp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Best-effort online lookup of exact coordinates for a place. */
final class Geocode {

    private static final String ENDPOINT = "https://nominatim.openstreetmap.org/search";

    private Geocode() {}

    /** Returns {lat, lon}, or null when nothing suitable was found. */
    static double[] lookup(Cities.City city) {
        HttpURLConnection connection = null;
        try {
            String query = city.name + "، " + city.county + "، " + city.province + "، ایران";
            String url = ENDPOINT
                    + "?format=jsonv2&limit=5&countrycodes=ir&accept-language=fa"
                    + "&q=" + URLEncoder.encode(query, "UTF-8");
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(6000);
            connection.setReadTimeout(6000);
            connection.setRequestProperty("User-Agent", "AzanNative/1.0 (ir.azan.nativeapp)");
            connection.setRequestProperty("Accept", "application/json");
            if (connection.getResponseCode() != 200) return null;

            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
            }

            JSONArray results = new JSONArray(body.toString());
            for (int i = 0; i < results.length(); i++) {
                JSONObject item = results.getJSONObject(i);
                if (!"place".equals(item.optString("category"))) continue;
                String type = item.optString("type");
                if (!"city".equals(type) && !"town".equals(type) && !"village".equals(type)
                        && !"hamlet".equals(type) && !"locality".equals(type)) continue;
                double lat = item.getDouble("lat");
                double lon = item.getDouble("lon");
                if (lat < 24 || lat > 40 || lon < 43 || lon > 64) continue;
                return new double[]{lat, lon};
            }
        } catch (Exception ignored) {
            // Offline or service unavailable: caller falls back to the county centre.
        } finally {
            if (connection != null) connection.disconnect();
        }
        return null;
    }
}
