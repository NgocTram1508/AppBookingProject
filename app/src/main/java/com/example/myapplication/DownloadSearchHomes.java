package com.example.myapplication;

import android.app.ProgressDialog;
import android.content.Context;
import android.os.AsyncTask;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.net.URL;
import java.net.URLConnection;

public class DownloadSearchHomes extends AsyncTask<String, Void, String> {

    public static final String API = "http://10.0.2.2:8080/bookingPHP/search.php";

    public interface OnSearchLoaded {
        void onLoaded(String json);
        void onError(Exception e);
    }

    private final Context ctx;
    private final OnSearchLoaded cb;
    private final boolean showProgress;
    private ProgressDialog pd;
    private Exception error;

    public DownloadSearchHomes(Context ctx, OnSearchLoaded cb, boolean showProgress) {
        this.ctx = ctx; this.cb = cb; this.showProgress = showProgress;
    }

    @Override protected void onPreExecute() {
        if (!showProgress) return;
        pd = new ProgressDialog(ctx);
        pd.setMessage("Đang tìm…");
        pd.setCancelable(false);
        pd.show();
    }

    @Override protected String doInBackground(String... qs) {
        BufferedReader br = null;
        try {
            String q = (qs.length > 0 ? qs[0] : "");
            String url = q.isEmpty()
                    ? API
                    : API + "?q=" + URLEncoder.encode(q, "UTF-8");
            URLConnection c = new URL(url).openConnection();
            c.setConnectTimeout(10000); c.setReadTimeout(10000);
            br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder(); String line;
            while ((line = br.readLine()) != null) sb.append(line);
            String json = sb.toString();
            if (json.startsWith("\uFEFF")) json = json.substring(1);
            return json.trim();
        } catch (Exception e) { error = e; return null; }
        finally { try { if (br != null) br.close(); } catch (Exception ignore) {} }
    }

    @Override protected void onPostExecute(String json) {
        if (pd != null && pd.isShowing()) pd.dismiss();
        if (error != null) cb.onError(error);
        else cb.onLoaded(json == null ? "[]" : json);
    }
}
