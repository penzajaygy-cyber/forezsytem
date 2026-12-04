package com.joellnpc.penzsosmed;

import android.Manifest;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {

    private EditText etUrl;
    private Button btnFetch;
    private LinearLayout llResults;
    private CheckBox cbBypass;
    private final OkHttpClient http = new OkHttpClient();
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etUrl = findViewById(R.id.etUrl);
        btnFetch = findViewById(R.id.btnFetch);
        llResults = findViewById(R.id.llResults);
        cbBypass = findViewById(R.id.cbBypass);

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        btnFetch.setOnClickListener(v -> fetch());
    }

    private void fetch() {
        String url = etUrl.getText().toString().trim();
        if (url.isEmpty()) {
            Toast.makeText(this, "Isi link dulu", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!url.startsWith("http")) url = "https://" + url;
        llResults.removeAllViews();

        if (LinkResolver.isDirectFile(url)) {
            List<String> one = new ArrayList<>();
            one.add(url);
            showResult(one);
            return;
        }

        Toast.makeText(this, "Mengambil halaman...", Toast.LENGTH_SHORT).show();
        final String base = url;
        Request req = new Request.Builder().url(url)
                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/122.0 Safari/537.36")
                .build();
        http.newCall(req).enqueue(new Callback() {
            @Override public void onFailure(Call call, IOException e) {
                main.post(() -> Toast.makeText(MainActivity.this,
                        "Gagal: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override public void onResponse(Call call, Response resp) throws IOException {
                String body = resp.body() != null ? resp.body().string() : "";
                List<String> found = LinkResolver.findAll(body, resp.request().url().toString());
                if (found.isEmpty()) found.add(base);
                main.post(() -> showResult(found));
            }
        });
    }

    private void showResult(List<String> urls) {
        llResults.removeAllViews();
        for (String u : urls) {
            final String fUrl = u;
            String n = u.substring(u.lastIndexOf('/') + 1);
            int q = n.indexOf('?');
            if (q > 0) n = n.substring(0, q);
            if (n.isEmpty() || !n.contains(".")) n = "file_" + System.currentTimeMillis();
            final String fName = n;

            TextView t = new TextView(this);
            t.setText(fName);
            t.setTextColor(getResources().getColor(R.color.text_light));
            llResults.addView(t);

            Button b = new Button(this);
            b.setText("Unduh");
            b.setOnClickListener(v -> {
                if (cbBypass.isChecked()) {
                    DownloadHelper.resolveAndDownload(MainActivity.this, fUrl, fName);
                } else {
                    DownloadHelper.enqueue(MainActivity.this, fUrl, fName);
                }
            });
            llResults.addView(b);
        }
    }
  }
