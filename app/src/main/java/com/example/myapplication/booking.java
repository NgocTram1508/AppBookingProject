package com.example.myapplication;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Locale;

public class booking extends AppCompatActivity {

    private static final String BASE_IMG = "http://10.0.2.2:8080/bookingPHP/";

    private EditText edtSearchCity;
    private RecyclerView rv;
    private final ArrayList<HomeItem> all = new ArrayList<>();
    private final ArrayList<HomeItem> show = new ArrayList<>();
    private HomeAdapter adapter;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_booking);

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        NavHelper.setup(bottomNav, this, R.id.nav_bookings);

        edtSearchCity = findViewById(R.id.edtSearchCity);
        rv = findViewById(R.id.recyclerBooking);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HomeAdapter(show);
        rv.setAdapter(adapter);

        edtSearchCity.requestFocus();

        // 1) tải full list 1 lần
        new DownloadSearchAll(this, new DownloadSearchAll.OnLoaded() {
            @Override public void ok(String json) {
                try {
                    org.json.JSONArray arr = new org.json.JSONArray(json);
                    all.clear(); show.clear();
                    for (int i=0;i<arr.length();i++){
                        org.json.JSONObject o = arr.getJSONObject(i);
                        int id       = o.optInt("home_id");
                        String name  = o.optString("homestay_name");
                        String desc  = o.optString("home_description",
                                o.optString("homestay_description",""));
                        String price = o.optString("price");
                        String img   = o.optString("home_image", o.optString("image",""));
                        String city  = o.optString("city","");
                        if (!img.isEmpty() && !img.startsWith("http")) img = BASE_IMG + img;
                        all.add(new HomeItem(id,name,desc,price,img,city));
                    }
                    show.addAll(all);
                    adapter.notifyDataSetChanged();
                } catch (Exception e) {
                    android.widget.Toast.makeText(booking.this,
                            "Parse lỗi", android.widget.Toast.LENGTH_SHORT).show();
                }
            }
            @Override public void err(Exception e) {
                android.widget.Toast.makeText(booking.this,
                        "Lỗi tải dữ liệu: "+e.getMessage(), android.widget.Toast.LENGTH_LONG).show();
            }
        }).execute();

        // 2) gõ tới đâu lọc tới đó (không enter)
        edtSearchCity.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s,int st,int c,int a) {}
            @Override public void onTextChanged(CharSequence s,int st,int b,int c) {
                filterLocal(s==null?"":s.toString());
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
    }

    /** lọc local theo city (bỏ dấu + không phân biệt hoa/thường) */
    private void filterLocal(String q){
        String key = normalize(q);
        show.clear();
        if (key.isEmpty()) {
            show.addAll(all);
        } else {
            for (HomeItem h : all) {
                if (normalize(h.city).contains(key)) show.add(h);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private static String normalize(String s){
        if (s==null) return "";
        String t = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD);
        t = t.replaceAll("\\p{InCombiningDiacriticalMarks}+","");
        return t.toLowerCase().trim();
    }

    /* ===== Model ===== */
    static class HomeItem {
        final int id; final String title, desc, price, img, city;
        HomeItem(int id,String title,String desc,String price,String img,String city){
            this.id=id; this.title=title; this.desc=desc; this.price=price; this.img=img; this.city=city;
        }
    }

    /* ===== Adapter (tối giản, không Picasso) ===== */
    class HomeAdapter extends RecyclerView.Adapter<HomeAdapter.VH> {
        final ArrayList<HomeItem> list;
        final android.util.LruCache<String, android.graphics.Bitmap> cache =
                new android.util.LruCache<String, android.graphics.Bitmap>(
                        (int)(Runtime.getRuntime().maxMemory()/1024/8)) {
                    @Override protected int sizeOf(String k, android.graphics.Bitmap v){ return v.getByteCount()/1024; }
                };

        HomeAdapter(ArrayList<HomeItem> l){ list=l; setHasStableIds(true); }
        @Override public long getItemId(int position){ return list.get(position).id; }

        class VH extends RecyclerView.ViewHolder implements View.OnClickListener {
            ImageView img; TextView tvName, tvDesc, tvPrice;
            VH(View v){
                super(v);
                img=v.findViewById(R.id.imgHome);
                tvName=v.findViewById(R.id.tvHome);
                tvDesc=v.findViewById(R.id.tvDescript);
                tvPrice=v.findViewById(R.id.tvPrice);
                v.setOnClickListener(this);
            }
            @Override public void onClick(View v) {
                int p=getAdapterPosition(); if (p==RecyclerView.NO_POSITION) return;
                HomeItem it=list.get(p);
                android.content.Intent i =
                        new android.content.Intent(v.getContext(), room_detail.class);
                i.putExtra("home_id", it.id);
                v.getContext().startActivity(i);
            }
        }

        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p,int t){
            View v = android.view.LayoutInflater.from(p.getContext()).inflate(R.layout.item_home, p, false);
            return new VH(v);
        }
        @Override public void onBindViewHolder(@NonNull VH h,int pos){
            HomeItem it=list.get(pos);
            h.tvName.setText(it.title==null?"":it.title);
            h.tvDesc.setText(it.desc==null?"":it.desc);
            h.tvPrice.setText(it.price==null?"":it.price+" VNĐ/Đêm");
            bindImage(h.img, it.img, cache);
        }
        @Override public int getItemCount(){ return list.size(); }
    }

    private static void bindImage(ImageView v,String url,
                                  android.util.LruCache<String, android.graphics.Bitmap> cache){
        if (url==null || url.isEmpty()){ v.setImageDrawable(null); return; }
        android.graphics.Bitmap b = cache.get(url);
        if (b!=null){ v.setImageBitmap(b); return; }
        v.setImageDrawable(null);
        new android.os.AsyncTask<Void,Void,android.graphics.Bitmap>(){
            @Override protected android.graphics.Bitmap doInBackground(Void... vv){
                try{
                    java.net.URLConnection c = new java.net.URL(url).openConnection();
                    c.setConnectTimeout(10000); c.setReadTimeout(10000);
                    java.io.InputStream is = c.getInputStream();
                    android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeStream(is);
                    is.close(); return bm;
                }catch(Exception e){ return null; }
            }
            @Override protected void onPostExecute(android.graphics.Bitmap bm){
                if (bm!=null){ cache.put(url,bm); v.setImageBitmap(bm); }
            }
        }.executeOnExecutor(android.os.AsyncTask.THREAD_POOL_EXECUTOR);
    }
}
