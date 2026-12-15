package com.parsa.morning;

import org.json.JSONArray;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.Scanner;

public final class WeatherClient {
    public static class Forecast {
        public String speech;
        public String display;
    }
    public static Forecast load() throws Exception {
        URL url = new URL("https://api.open-meteo.com/v1/forecast?latitude=38.08&longitude=46.29&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&current=temperature_2m,weather_code&timezone=Asia%2FTehran&forecast_days=4");
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(12000); c.setRequestMethod("GET");
        try (Scanner s = new Scanner(c.getInputStream(), "UTF-8")) {
            StringBuilder b = new StringBuilder(); while (s.hasNextLine()) b.append(s.nextLine());
            JSONObject root = new JSONObject(b.toString());
            JSONObject daily = root.getJSONObject("daily");
            JSONArray dates = daily.getJSONArray("time");
            JSONArray highs = daily.getJSONArray("temperature_2m_max");
            JSONArray lows = daily.getJSONArray("temperature_2m_min");
            JSONArray codes = daily.getJSONArray("weather_code");
            JSONArray rain = daily.getJSONArray("precipitation_probability_max");
            String[] days = {"امروز", "فردا", "پس‌فردا", "سه‌روز بعد"};
            StringBuilder speech = new StringBuilder("آب‌وهوای تبریز: ");
            StringBuilder display = new StringBuilder("پیش‌بینی آب‌وهوای تبریز\n");
            for (int i=0; i<dates.length(); i++) {
                String desc = description(codes.getInt(i));
                String line = String.format(Locale.US, "%s: %s، کمینه %.0f و بیشینه %.0f درجه، احتمال بارش %d درصد",
                        days[i], desc, lows.getDouble(i), highs.getDouble(i), rain.isNull(i)?0:rain.getInt(i));
                speech.append(line).append(". ");
                display.append(line).append("\n");
            }
            Forecast f = new Forecast(); f.speech = speech.toString(); f.display = display.toString();
            c.disconnect(); return f;
        } finally { c.disconnect(); }
    }
    static String description(int code) {
        if (code == 0) return "آسمان صاف";
        if (code <= 3) return "کمی تا نیمه‌ابری";
        if (code <= 48) return "مه‌آلود";
        if (code <= 57) return "نم‌نم باران";
        if (code <= 67) return "بارانی";
        if (code <= 77) return "برفی";
        if (code <= 82) return "رگبار باران";
        if (code <= 86) return "رگبار برف";
        if (code >= 95) return "احتمال رعدوبرق";
        return "متغیر";
    }
}
