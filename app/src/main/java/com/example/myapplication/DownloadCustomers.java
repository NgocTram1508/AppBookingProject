package com.example.myapplication;

import android.app.ProgressDialog;
import android.content.Context;
import android.os.AsyncTask;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLConnection;


public class DownloadCustomers extends AsyncTask<Void, Void, String> {

    public static final String API_URL = "http://10.0.2.2:8080/bookingPHP/customers.php";

    /** Callback trả kết quả cho Activity/Fragment */
    public interface OnCustomersLoaded {
        void onLoaded(String json);
        void onError(Exception e);
    }

    private final Context ctx;
    private final OnCustomersLoaded cb;
    private final String url;
    private final boolean showProgress;

    private ProgressDialog pd;
    private Exception error;

    /** Dùng URL mặc định */
    public DownloadCustomers(Context ctx, OnCustomersLoaded cb) {
        this(ctx, cb, API_URL, true);
    }

    /** Tùy biến URL/hiển thị progress */
    public DownloadCustomers(Context ctx, OnCustomersLoaded cb, String url, boolean showProgress) {
        this.ctx = ctx;
        this.cb = cb;
        this.url = url;
        this.showProgress = showProgress;
    }

    @Override protected void onPreExecute() {
        if (showProgress) {
            pd = new ProgressDialog(ctx);
            pd.setTitle("Waiting");
            pd.setMessage("Loading locations...");
            pd.setCancelable(false);
            pd.show();
        }
    }

    @Override protected String doInBackground(Void... voids) {
        BufferedReader br = null;
        try {
            URLConnection c = new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);

            br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);

            String json = sb.toString();
            if (json.startsWith("\uFEFF")) json = json.substring(1);
            return json.trim();
        } catch (Exception e) {
            error = e;
            return null;
        } finally {
            try { if (br != null) br.close(); } catch (Exception ignore) {}
        }
    }

    @Override protected void onPostExecute(String json) {
        if (pd != null && pd.isShowing()) pd.dismiss();
        if (error != null) {
            if (cb != null) cb.onError(error);
        } else {
            if (cb != null) cb.onLoaded(json == null ? "[]" : json);
        }
    }
}
