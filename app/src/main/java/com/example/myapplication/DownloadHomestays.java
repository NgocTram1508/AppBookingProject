package com.example.myapplication;

import android.app.ProgressDialog;
import android.content.Context;
import android.os.AsyncTask;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLConnection;

public class DownloadHomestays extends AsyncTask<Void, Void, String> {

    public static final String API_URL = "http://10.0.2.2:8080/bookingPHP/homestays.php";

    public interface OnHomestaysLoaded {
        void onHomestaysLoaded(String json);
        void onHomestaysError(Exception e);
    }

    private final Context ctx;
    private final OnHomestaysLoaded cb;
    private final String url;
    private final boolean showProgress;

    private ProgressDialog pd;
    private Exception error;

    public DownloadHomestays(Context ctx, OnHomestaysLoaded cb) {
        this(ctx, cb, API_URL, true);
    }
    public DownloadHomestays(Context ctx, OnHomestaysLoaded cb, String url, boolean showProgress) {
        this.ctx = ctx; this.cb = cb; this.url = url; this.showProgress = showProgress;
    }

    @Override protected void onPreExecute() {
        if (showProgress) {
            pd = new ProgressDialog(ctx);
            pd.setTitle("Waiting");
            pd.setMessage("Loading homestays...");
            pd.setCancelable(false);
            pd.show();
        }
    }

    @Override protected String doInBackground(Void... voids) {
        BufferedReader br = null;
        try {
            URLConnection c = new URL(url).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line; while ((line = br.readLine()) != null) sb.append(line);
            String json = sb.toString();
            if (json.startsWith("\uFEFF")) json = json.substring(1);
            Log.d("DL_HOMESTAYS", "json=" + json);
            return json.trim();
        } catch (Exception e) {
            error = e; Log.e("DL_HOMESTAYS", "download error", e);
            return null;
        } finally {
            try { if (br != null) br.close(); } catch (Exception ignore) {}
        }
    }

    @Override protected void onPostExecute(String json) {
        if (pd != null && pd.isShowing()) pd.dismiss();
        if (error != null) { if (cb != null) cb.onHomestaysError(error); }
        else { if (cb != null) cb.onHomestaysLoaded(json == null ? "[]" : json); }
    }
}