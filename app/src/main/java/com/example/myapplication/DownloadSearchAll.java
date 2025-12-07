package com.example.myapplication;

import android.content.Context;
import android.os.AsyncTask;


public class DownloadSearchAll extends AsyncTask<Void, Void, String> {

    public static final String API = "http://10.0.2.2:8080/bookingPHP/search.php";

    interface OnLoaded { void ok(String json); void err(Exception e); }

    private final Context ctx; private final OnLoaded cb;
    private Exception error; private android.app.ProgressDialog pd;

    public DownloadSearchAll(Context c, OnLoaded cb){ this.ctx=c; this.cb=cb; }

    @Override protected void onPreExecute() {
        pd = new android.app.ProgressDialog(ctx);
        pd.setMessage("Đang tải dữ liệu…");
        pd.setCancelable(false);
        pd.show();
    }

    @Override protected String doInBackground(Void... v) {
        java.io.BufferedReader br = null;
        try {
            java.net.URLConnection c = new java.net.URL(API).openConnection();
            c.setConnectTimeout(10000); c.setReadTimeout(10000);
            br = new java.io.BufferedReader(new java.io.InputStreamReader(c.getInputStream(),"UTF-8"));
            StringBuilder sb = new StringBuilder(); String line;
            while ((line=br.readLine()) != null) sb.append(line);
            String json = sb.toString();
            if (json.startsWith("\uFEFF")) json = json.substring(1);
            return json.trim();
        } catch (Exception e){ error=e; return null; }
        finally { try{ if(br!=null) br.close(); }catch(Exception ignore){} }
    }

    @Override protected void onPostExecute(String json) {
        if (pd!=null && pd.isShowing()) pd.dismiss();
        if (error!=null) cb.err(error);
        else cb.ok(json==null?"[]":json);
    }
}

