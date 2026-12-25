package com.superbrowserx;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

public final class GameAssetCache {
    private static final int MAX_COLLECTIONS = 20;
    private final Context context;
    private final File root;

    public GameAssetCache(Context context) {
        this.context = context.getApplicationContext();
        root = new File(context.getFilesDir(), "game_assets");
        if (!root.exists()) root.mkdirs();
    }

    // JSON schema: {"name":"Game","files":[{"url":"https://...","path":"asset.bin","sha256":"optional"}]}
    public void importManifest(String json) {
        new Thread(() -> {
            File stage = null;
            try {
                JSONObject manifest = new JSONObject(json);
                String name = manifest.optString("name", "game")
                    .replaceAll("[^A-Za-z0-9_-]", "_");
                JSONArray files = manifest.getJSONArray("files");
                if (files.length() == 0) throw new IOException("فهرست فایل خالی است");
                stage = new File(root, ".staging_" + UUID.randomUUID());
                if (!stage.mkdirs()) throw new IOException("ساخت پوشه موقت ناموفق بود");
                JSONArray records = new JSONArray();

                for (int i = 0; i < files.length(); i++) {
                    JSONObject item = files.getJSONObject(i);
                    String url = item.getString("url");
                    String rel = item.optString("path", "file_" + i).replace("\\", "/");
                    if (rel.startsWith("/") || rel.contains("../") || rel.equals(".."))
                        throw new IOException("مسیر فایل نامعتبر است");
                    File target = new File(stage, rel);
                    File parent = target.getParentFile();
                    if (parent != null && !parent.exists() && !parent.mkdirs())
                        throw new IOException("ساخت پوشه مقصد ناموفق بود");

                    HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                    conn.setConnectTimeout(20000);
                    conn.setReadTimeout(45000);
                    conn.setInstanceFollowRedirects(true);
                    try {
                        int status = conn.getResponseCode();
                        if (status < 200 || status >= 300)
                            throw new IOException("HTTP " + status + " برای " + rel);
                        try (InputStream in = conn.getInputStream();
                             OutputStream out = new BufferedOutputStream(new FileOutputStream(target))) {
                            byte[] buffer = new byte[65536];
                            int n;
                            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                        }
                    } finally {
                        conn.disconnect();
                    }

                    String digest = sha256(target);
                    String expected = item.optString("sha256", "");
                    if (!expected.isEmpty() && !expected.equalsIgnoreCase(digest))
                        throw new IOException("SHA-256 نامعتبر: " + rel);
                    JSONObject rec = new JSONObject();
                    rec.put("url", url);
                    rec.put("path", rel);
                    rec.put("bytes", target.length());
                    rec.put("sha256", digest);
                    records.put(rec);
                }

                JSONObject committed = new JSONObject();
                committed.put("name", name);
                committed.put("created", System.currentTimeMillis());
                committed.put("files", records);
                File mf = new File(stage, "manifest.json");
                try (FileOutputStream out = new FileOutputStream(mf)) {
                    out.write(committed.toString(2).getBytes("UTF-8"));
                    out.getFD().sync();
                }

                File finalDir = new File(root, name);
                File old = new File(root, ".old_" + UUID.randomUUID());
                if (finalDir.exists() && !finalDir.renameTo(old))
                    throw new IOException("انتقال نسخه قبلی ناموفق بود");
                if (!stage.renameTo(finalDir)) {
                    if (old.exists()) old.renameTo(finalDir);
                    throw new IOException("ثبت مجموعه جدید ناموفق بود");
                }
                stage = null;
                if (old.exists()) deleteTree(old);
                evictOldest();
                notifyUser("مجموعه ذخیره شد: " + name);
            } catch (Exception e) {
                if (stage != null) deleteTree(stage);
                notifyUser("ذخیره مجموعه ناموفق: " + e.getMessage());
            }
        }, "GameAssetCache").start();
    }

    private void evictOldest() {
        File[] dirs = root.listFiles(f -> f.isDirectory() && !f.getName().startsWith("."));
        if (dirs == null) return;
        Arrays.sort(dirs, Comparator.comparingLong(File::lastModified));
        while (dirs.length > MAX_COLLECTIONS) {
            deleteTree(dirs[0]);
            dirs = root.listFiles(f -> f.isDirectory() && !f.getName().startsWith("."));
            if (dirs == null) return;
            Arrays.sort(dirs, Comparator.comparingLong(File::lastModified));
        }
    }

    private static String sha256(File file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(file)) {
            byte[] b = new byte[65536];
            int n;
            while ((n = in.read(b)) != -1) md.update(b, 0, n);
        }
        StringBuilder s = new StringBuilder();
        for (byte b : md.digest()) s.append(String.format(Locale.US, "%02x", b));
        return s.toString();
    }

    private static void deleteTree(File file) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) deleteTree(child);
        }
        file.delete();
    }

    private void notifyUser(String message) {
        new Handler(Looper.getMainLooper()).post(() ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show());
    }

    public File getRoot() { return root; }
}
