package com.example.myapplication;

import android.app.AlertDialog;
import android.app.Dialog;
import android.app.ProgressDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;

public class location_detail extends DialogFragment
        implements DownloadLocationDetail.OnLocationLoaded {

    private static final String ARG_ID = "location_id";
    private static final String BASE = "http://10.0.2.2:8080/bookingPHP/";

    public static location_detail newInstance(int locationId){
        Bundle b = new Bundle();
        b.putInt(ARG_ID, locationId);
        location_detail f = new location_detail();
        f.setArguments(b);
        return f;
    }

    private ImageView img;
    private TextView tvCity, tvDesc;
    private android.app.AlertDialog dialog;

    @NonNull @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        View view = LayoutInflater.from(requireContext())
                .inflate(R.layout.activity_location_detail, null, false);

        img = view.findViewById(R.id.Image);
        tvCity = view.findViewById(R.id.txtLocation);
        tvDesc = view.findViewById(R.id.txtMota);

        dialog = new android.app.AlertDialog.Builder(requireContext())
                .setView(view)
                .setPositiveButton("Đóng", (d,w) -> dismiss())
                .create();
        dialog.setCanceledOnTouchOutside(true);
        setCancelable(true);

        int id = getArguments() == null ? -1 : getArguments().getInt(ARG_ID, -1);
        new DownloadLocationDetail(requireContext(), this, id).execute();
        return dialog;
    }

    @Override public void onLocationLoaded(String json) {
        try {
            JSONObject o = parseToObject(json);
            String city = o.optString("city", "");
            String desc = o.optString("description", "");
            String imgUrl = o.optString("location_image", "");
            if (imgUrl.length()>0 && !imgUrl.startsWith("http")) imgUrl = BASE + imgUrl;

            tvCity.setText(city);
            tvDesc.setText(desc);
            loadImage(imgUrl, img);
        } catch (Exception e) {

        }
    }

    @Override public void onLocationError(Exception e) {
        if (tvDesc != null) tvDesc.setText("Lỗi mạng: " + e.getMessage());
    }

    private JSONObject parseToObject(String json) throws org.json.JSONException {
        String t = json == null ? "" : json.trim();
        if (t.startsWith("{")) return new org.json.JSONObject(t);
        if (t.startsWith("[")) {
            org.json.JSONArray a = new org.json.JSONArray(t);
            if (a.length()==0) throw new org.json.JSONException("JSON rỗng");
            return a.getJSONObject(0);
        }
        throw new org.json.JSONException("JSON không hợp lệ: " + t);
    }

    private void loadImage(String url, ImageView target){
        if (url == null || url.isEmpty()) { target.setImageDrawable(null); return; }
        new android.os.AsyncTask<Void,Void,android.graphics.Bitmap>(){
            @Override protected android.graphics.Bitmap doInBackground(Void... v){
                try {
                    java.net.URLConnection c = new java.net.URL(url).openConnection();
                    c.setConnectTimeout(10000); c.setReadTimeout(10000);
                    java.io.InputStream is = c.getInputStream();
                    android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeStream(is);
                    is.close(); return bm;
                } catch (Exception e){ return null; }
            }
            @Override protected void onPostExecute(android.graphics.Bitmap bm){
                if (bm != null) target.setImageBitmap(bm);
            }
        }.executeOnExecutor(android.os.AsyncTask.THREAD_POOL_EXECUTOR);
    }
}
