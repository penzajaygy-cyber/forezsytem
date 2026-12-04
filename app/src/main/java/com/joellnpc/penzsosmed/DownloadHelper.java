package com.joellnpc.penzsosmed;

import android.app.DownloadManager;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.widget.Toast;

public class DownloadHelper {

    public static void enqueue(Context ctx, String url, String name) {
        try {
            if (name == null || name.isEmpty()) name = "file_" + System.currentTimeMillis();
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            r.addRequestHeader("User-Agent", "Mozilla/5.0 (Linux; Android 13) Chrome/122.0 Mobile Safari/537.36");
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
            dm.enqueue(r);
            Toast.makeText(ctx, "Mengunduh: " + name, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(ctx, "Gagal unduh: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    public static void resolveAndDownload(Context ctx, String url, String suggestedName) {
        if (url == null || url.isEmpty()) {
            Toast.makeText(ctx, "URL kosong", Toast.LENGTH_SHORT).show();
            return;
        }

        if (LinkResolver.isDirectFile(url)) {
            enqueue(ctx, url, suggestedName);
            return;
        }

        Toast.makeText(ctx, "Memproses bypass iklan...", Toast.LENGTH_SHORT).show();

        LinkResolver.resolve(url, new LinkResolver.ResolveCallback() {
            @Override public void onResolved(String directUrl, String via) {
                Toast.makeText(ctx, "Bypass OK (" + via + ")", Toast.LENGTH_SHORT).show();
                enqueue(ctx, directUrl, suggestedName);
            }

            @Override public void onFail(String reason, String originalUrl) {
                Toast.makeText(ctx, "Bypass gagal, unduh URL asli: " + reason,
                        Toast.LENGTH_LONG).show();
                enqueue(ctx, originalUrl, suggestedName);
            }
        });
    }
}
