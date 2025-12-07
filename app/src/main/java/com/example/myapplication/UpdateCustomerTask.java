package com.example.myapplication;

import android.content.Context;
import android.os.AsyncTask;

public class UpdateCustomerTask extends AsyncTask<Object, Void, Boolean> {
    public interface Callback { void onDone(boolean ok, String msg); }

    private final Context ctx; private final Callback cb;
    private android.app.ProgressDialog pd; private String err="";

    private static final String API = "http://10.0.2.2:8080/bookingPHP/customer_update.php";

    public UpdateCustomerTask(Context c, Callback cb){ this.ctx=c; this.cb=cb; }

    @Override protected void onPreExecute() {
        pd = new android.app.ProgressDialog(ctx);
        pd.setMessage("Đang lưu..."); pd.setCancelable(false); pd.show();
    }
    @Override protected Boolean doInBackground(Object... p) {
        try {
            int id       = (Integer) p[0];
            String name  = (String) p[1];
            String email = (String) p[2];
            String sdt   = (String) p[3];
            String dob   = (String) p[4];
            String ava   = (String) p[5];

            java.net.URL url = new java.net.URL(API);
            java.net.HttpURLConnection con = (java.net.HttpURLConnection) url.openConnection();
            con.setRequestMethod("POST");
            con.setDoOutput(true);
            con.setConnectTimeout(10000); con.setReadTimeout(10000);
            con.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");

            String body = "customer_id=" + java.net.URLEncoder.encode(String.valueOf(id), "UTF-8")
                    + "&customer_name=" + java.net.URLEncoder.encode(name, "UTF-8")
                    + "&email=" + java.net.URLEncoder.encode(email, "UTF-8")
                    + "&sdt=" + java.net.URLEncoder.encode(sdt, "UTF-8")
                    + "&ngaysinh=" + java.net.URLEncoder.encode(dob, "UTF-8")
                    + "&avatar=" + java.net.URLEncoder.encode(ava, "UTF-8");

            java.io.OutputStream os = con.getOutputStream();
            os.write(body.getBytes("UTF-8")); os.flush(); os.close();

            int code = con.getResponseCode();
            java.io.BufferedReader br = new java.io.BufferedReader(
                    new java.io.InputStreamReader(
                            (code>=200 && code<300) ? con.getInputStream() : con.getErrorStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder(); String line;
            while((line=br.readLine())!=null) sb.append(line); br.close();

            String resp = sb.toString().trim();

            boolean ok = false;
            try {
                org.json.JSONObject o = new org.json.JSONObject(resp);
                ok = o.optBoolean("ok", false);
                if (!ok) err = o.optString("error", resp);
            } catch (Exception ignore) {
                ok = "OK".equalsIgnoreCase(resp);
                if (!ok) err = resp;
            }
            return ok;
        } catch (Exception e) { err = e.getMessage(); return false; }
    }
    @Override protected void onPostExecute(Boolean ok) {
        if (pd!=null && pd.isShowing()) pd.dismiss();
        if (cb!=null) cb.onDone(ok, err);
    }
}

