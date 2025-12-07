package com.example.myapplication;

import android.app.ProgressDialog;
import android.content.Context;
import android.os.AsyncTask;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLConnection;

public class DownloadRoomDetail extends AsyncTask<Void, Void, String> {

    public static final String API_URL = "http://10.0.2.2:8080/bookingPHP/roomDetail.php";

    public interface OnRoomDetailLoaded {
        void onRoomLoaded(String json);
        void onRoomError(Exception e);
    }

    private final Context ctx;
    private final OnRoomDetailLoaded cb;
    private final String url;
    private ProgressDialog pd;
    private Exception error;

    public DownloadRoomDetail(Context ctx, OnRoomDetailLoaded cb, int homeId) {
        this.ctx = ctx;
        this.cb  = cb;
        this.url = API_URL + "?id=" + homeId;
        android.util.Log.d("DL_ROOM", "url=" + this.url);
    }

    @Override protected void onPreExecute() {
        pd = new ProgressDialog(ctx);
        pd.setTitle("Waiting");
        pd.setMessage("Loading room detail...");
        pd.setCancelable(false);
        pd.show();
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
            Log.d("DL_ROOM", "json=" + json);
            return json.trim();
        } catch (Exception e) {
            error = e; return null;
        } finally { try { if (br != null) br.close(); } catch (Exception ignore) {} }
    }

    @Override protected void onPostExecute(String json) {
        if (pd != null && pd.isShowing()) pd.dismiss();
        if (error != null) cb.onRoomError(error);
        else cb.onRoomLoaded(json == null ? "{}" : json);
    }
}
