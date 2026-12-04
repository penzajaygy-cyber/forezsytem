package com.joellnpc.penzsosmed;

import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class LinkResolver {

    private static final OkHttpClient client = new OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build();

    private static final Handler main = new Handler(Looper.getMainLooper());

    private static final Pattern P_DIRECT_FILE = Pattern.compile(
            "https?://[^\"'\\s<>\\\\]+\\.(mp4|mp3|m4a|webm|mkv|jpg|jpeg|png|gif|zip|rar|pdf|apk)(\\?[^\"'\\s<>\\\\]*)?",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern P_META_REFRESH = Pattern.compile(
            "<meta[^>]+http-equiv=[\"']refresh[\"'][^>]+content=[\"'][^\"']*url=([^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern P_JS_REDIRECT = Pattern.compile(
            "(?:window\\.location(?:\\.href)?|location\\.(?:href|replace))\\s*(?:=|\\()\\s*[\"']([^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern P_DATA_URL = Pattern.compile(
            "data-[a-z-]+=[\"'](https?://[^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern P_IFRAME_SRC = Pattern.compile(
            "<iframe[^>]+src=[\"']([^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern P_FORM_ACTION = Pattern.compile(
            "<form[^>]+action=[\"']([^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE);

    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) "
            + "Chrome/122.0.0.0 Safari/537.36";

    public interface ResolveCallback {
        void onResolved(String directUrl, String via);
        void onFail(String reason, String originalUrl);
    }

    public static boolean isDirectFile(String url) {
        if (url == null) return false;
        return P_DIRECT_FILE.matcher(url).matches();
    }

    public static List<String> findAll(String html, String baseUrl) {
        List<String> out = new ArrayList<>();
        if (html == null) return out;
        Matcher m = P_DIRECT_FILE.matcher(html);
        while (m.find()) {
            String u = abs(m.group().replace("\\/", "/"), baseUrl);
            if (!out.contains(u)) out.add(u);
        }
        return out;
    }

    public static void resolve(String originalUrl, ResolveCallback cb) {
        if (isDirectFile(originalUrl)) {
            cb.onResolved(originalUrl, "direct");
            return;
        }

        Request req = new Request.Builder()
                .url(originalUrl)
                .addHeader("User-Agent", UA)
                .addHeader("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .addHeader("Accept-Language", "en-US,en;q=0.9,id;q=0.8")
                .addHeader("Referer", "https://www.google.com/")
                .addHeader("DNT", "1")
                .build();

        client.newCall(req).enqueue(new Callback() {
            @Override public void onFailure(Call call, IOException e) {
                main.post(() -> cb.onFail("koneksi gagal: " + e.getMessage(), originalUrl));
            }

            @Override public void onResponse(Call call, Response resp) throws IOException {
                try {
                    String finalUrl = resp.request().url().toString();
                    String mime = resp.header("Content-Type", "");

                    if (mime != null && (mime.contains("video")
                            || mime.contains("audio")
                            || mime.contains("image")
                            || mime.contains("octet-stream"))) {
                        resp.close();
                        main.post(() -> cb.onResolved(finalUrl, "server-direct"));
                        return;
                    }

                    String body = resp.body() != null ? resp.body().string() : "";
                    String found = extract(body, finalUrl);
                    if (found != null) {
                        final String f = found;
                        main.post(() -> cb.onResolved(f, "html-extract"));
                    } else {
                        main.post(() -> cb.onResolved(finalUrl, "redirect-only"));
                    }
                } catch (Exception e) {
                    main.post(() -> cb.onFail("parse error: " + e.getMessage(), originalUrl));
                }
            }
        });
    }

    private static String extract(String html, String baseUrl) {
        if (html == null || html.isEmpty()) return null;

        Matcher m = P_DIRECT_FILE.matcher(html);
        String best = null;
        while (m.find()) {
            String u = m.group();
            if (u.toLowerCase().contains(".mp4") || u.toLowerCase().contains(".mp3")) {
                return abs(u, baseUrl);
            }
            if (best == null) best = u;
        }
        if (best != null) return abs(best, baseUrl);

        String u = first(html, P_META_REFRESH);
        if (u != null) return abs(u, baseUrl);

        u = first(html, P_JS_REDIRECT);
        if (u != null) return abs(u, baseUrl);

        u = first(html, P_DATA_URL);
        if (u != null) return abs(u, baseUrl);

        u = first(html, P_IFRAME_SRC);
        if (u != null && !u.contains("google") && !u.contains("ads")) return abs(u, baseUrl);

        u = first(html, P_FORM_ACTION);
        if (u != null) return abs(u, baseUrl);

        return null;
    }

    private static String first(String s, Pattern p) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : null;
    }

    private static String abs(String u, String base) {
        if (u == null) return null;
        if (u.startsWith("http://") || u.startsWith("https://")) return u;
        if (u.startsWith("//")) return "https:" + u;
        try {
            URL b = new URL(base);
            if (u.startsWith("/")) return b.getProtocol() + "://" + b.getHost() + u;
            return b.getProtocol() + "://" + b.getHost() + "/" + u;
        } catch (Exception e) {
            return u;
        }
    }
              }
