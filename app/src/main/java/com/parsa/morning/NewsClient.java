package com.parsa.morning;

import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class NewsClient {
    public static class News { public String display = "دریافت خبرها ناموفق بود."; public String urgent = ""; }
    public static News load() {
        News result = new News();
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL("https://feeds.bbci.co.uk/persian/rss.xml").openConnection();
            c.setConnectTimeout(10000); c.setReadTimeout(10000); c.setRequestProperty("User-Agent","ParsaMorning/1.0");
            InputStream in = c.getInputStream();
            XmlPullParser p = Xml.newPullParser(); p.setInput(in, "UTF-8");
            List<String> titles = new ArrayList<>(); String title = null; boolean inTitle = false;
            int event;
            while ((event = p.next()) != XmlPullParser.END_DOCUMENT && titles.size() < 12) {
                if (event == XmlPullParser.START_TAG && "title".equalsIgnoreCase(p.getName())) { inTitle = true; title = ""; }
                else if (event == XmlPullParser.TEXT && inTitle && title != null) title += p.getText();
                else if (event == XmlPullParser.END_TAG && "title".equalsIgnoreCase(p.getName()) && inTitle) {
                    inTitle = false;
                    if (title != null && !title.trim().isEmpty() && !title.contains("BBC")) titles.add(title.trim());
                }
            }
            in.close();
            StringBuilder out = new StringBuilder("مهم‌ترین تیترهای خبری\n");
            StringBuilder urgent = new StringBuilder();
            for (int i=0; i<titles.size(); i++) {
                String t = titles.get(i); out.append("• ").append(t).append("\n");
                String low = t.toLowerCase(Locale.ROOT);
                if (low.matches(".*(فوری|حمله|زلزله|انفجار|جنگ|آتش.?سوزی|هشدار|بحران|کشته|ترور|سیل).*") && urgent.length() == 0)
                    urgent.append("خبر مهم: ").append(t);
            }
            if (titles.isEmpty()) out.append("فعلاً خبری دریافت نشد.");
            result.display = out.toString(); result.urgent = urgent.toString();
        } catch (Exception ignored) {
            result.display = "اتصال به منبع خبر برقرار نشد؛ برای دریافت خبر، اینترنت را بررسی کن.";
        } finally { if (c != null) c.disconnect(); }
        return result;
    }
}
