package com.example.myapplication;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.AsyncTask;
import android.os.Bundle;
import android.util.LruCache;
import android.util.Log;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;

public class MContent extends Fragment
        implements DownloadLocations.OnLocationsLoaded,
        DownloadHomes.OnHomesLoaded,
        DownloadHomestays.OnHomestaysLoaded {

    private static final String BASE_FOR_IMAGES = "http://10.0.2.2:8080/bookingPHP/";

    // Destinations
    private RecyclerView recyclerDestinations;
    private final ArrayList<DestItem> destData = new ArrayList<>();
    private DestAdapter destAdapter;

    // Homes rẻ
    private RecyclerView recyclerHomes;
    private final ArrayList<HomeItem> homeData = new ArrayList<>();
    private HomeAdapter homeAdapter;

    // Homestays đề cử
    private RecyclerView recyclerHomestays;
    private final ArrayList<HomestayItem> homestayData = new ArrayList<>();
    private HomestayAdapter homestayAdapter;

    public MContent() {}

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_m_content, container, false);

        // Destinations
        recyclerDestinations = v.findViewById(R.id.recyclerDestinations);
        recyclerDestinations.setHasFixedSize(true);
        recyclerDestinations.setNestedScrollingEnabled(false);
        recyclerDestinations.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        destAdapter = new DestAdapter(destData);
        recyclerDestinations.setAdapter(destAdapter);

        // Homes rẻ
        recyclerHomes = v.findViewById(R.id.recyclerHomes);
        recyclerHomes.setHasFixedSize(true);
        recyclerHomes.setNestedScrollingEnabled(false);
        recyclerHomes.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        homeAdapter = new HomeAdapter(homeData);
        recyclerHomes.setAdapter(homeAdapter);

        // Homestays đề cử
        recyclerHomestays = v.findViewById(R.id.recyclerHomestays);
        recyclerHomestays.setHasFixedSize(true);
        recyclerHomestays.setNestedScrollingEnabled(false);
        recyclerHomestays.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        homestayAdapter = new HomestayAdapter(homestayData);
        recyclerHomestays.setAdapter(homestayAdapter);


        new DownloadLocations(requireContext(), this).execute();
        new DownloadHomes(requireContext(), this).execute();
        new DownloadHomestays(requireContext(), this).execute();

        return v;
    }

    /* ================= DESTINATIONS ================= */
    @Override public void onLoaded(String json) {
        if (!isAdded()) return;
        try {
            JSONArray arr = json.trim().startsWith("{") ? new JSONArray().put(new JSONObject(json)) : new JSONArray(json);
            destData.clear();
            for (int i=0;i<arr.length();i++){
                JSONObject o = arr.getJSONObject(i);
                int id = o.optInt("location_id", o.optInt("id"));
                String city = o.optString("city", "");
                String img  = o.optString("location_image", o.optString("image",""));
                if (img!=null && img.length()>0 && !img.startsWith("http")) img = BASE_FOR_IMAGES + img;
                destData.add(new DestItem(id, city, img));
            }
            destAdapter.notifyDataSetChanged();
        } catch (Exception e) {
            Log.e("LOC_PARSE","err",e);
        }
    }
    @Override public void onError(Exception e) {
        if (!isAdded()) return;

    }

    /* ================= HOMES RẺ ================= */
    @Override public void onHomesLoaded(String json) {
        if (!isAdded()) return;
        try {
            JSONArray arr = json.trim().startsWith("{") ? new JSONArray().put(new JSONObject(json)) : new JSONArray(json);
            homeData.clear();
            for (int i=0;i<arr.length();i++){
                JSONObject o = arr.getJSONObject(i);

                int id = o.optInt("home_id", o.optInt("id"));
                String homeTitle = o.optString("homestay_description",
                        o.optString("description",""));
                String desc = o.optString("home_description", "");
                String price = formatVND(o.optString("price",""));
                String img = o.optString("home_image",
                        o.optString("homestay_image",
                                o.optString("image","")));
                if (img!=null && img.length()>0 && !img.startsWith("http")) img = BASE_FOR_IMAGES + img;

                homeData.add(new HomeItem(id, homeTitle, desc, price, img));
            }
            homeAdapter.notifyDataSetChanged();
        } catch (Exception e) {
            Log.e("HOMES_PARSE","err",e);
        }
    }
    @Override public void onHomesError(Exception e) {
        if (!isAdded()) return;
    }
    private String formatVND(String s){
        try {
            long p = Long.parseLong(s.replaceAll("\\D",""));
            return p + " VNĐ/Đêm";
        } catch (Exception e){ return s; }
    }

    /* ================= HOMESTAYS ĐỀ CỬ ================= */
    @Override public void onHomestaysLoaded(String json) {
        if (!isAdded()) return;
        try {
            JSONArray arr = json.trim().startsWith("{") ? new JSONArray().put(new JSONObject(json)) : new JSONArray(json);
            homestayData.clear();
            for (int i=0;i<arr.length();i++){
                JSONObject o = arr.getJSONObject(i);
                int id = o.optInt("homestay_id", o.optInt("id"));
                String name = o.optString("homestay_name", "");
                String city = o.optString("city", "");
                String img  = o.optString("homestay_image", o.optString("image",""));
                if (img!=null && img.length()>0 && !img.startsWith("http")) img = BASE_FOR_IMAGES + img;
                homestayData.add(new HomestayItem(id, name, city, img));
            }
            homestayAdapter.notifyDataSetChanged();
        } catch (Exception e) {
            Log.e("HST_PARSE","err",e);
            Toast.makeText(requireContext(), "Parse JSON homestays lỗi", Toast.LENGTH_SHORT).show();
        }
    }
    @Override public void onHomestaysError(Exception e) {
        if (!isAdded()) return;
    }

    /* ----------------- MODELS ----------------- */
    static class DestItem      { final int id; final String city; final String imageUrl; DestItem(int id,String city,String img){this.id=id;this.city=city;this.imageUrl=img;} }
    static class HomeItem      { final int id; final String title, desc, price, imageUrl; HomeItem(int id,String t,String d,String p,String img){this.id=id;this.title=t;this.desc=d;this.price=p;this.imageUrl=img;} }
    static class HomestayItem  { final int id; final String name, city, imageUrl; HomestayItem(int id,String n,String c,String img){this.id=id;this.name=n;this.city=c;this.imageUrl=img;} }

    /* ----------------- ADAPTERS ----------------- */
    class DestAdapter extends RecyclerView.Adapter<DestAdapter.VH> {
        final ArrayList<DestItem> list; final LruCache<String,Bitmap> cache = new LruCache<>((int)(Runtime.getRuntime().maxMemory()/1024/16));
        DestAdapter(ArrayList<DestItem> l){ list=l; }
        class VH extends RecyclerView.ViewHolder { ImageView img; TextView tv;
            VH(View v){ super(v); img=v.findViewById(R.id.imgLocation); tv=v.findViewById(R.id.tvCity); } }
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p,int t){ View v=LayoutInflater.from(p.getContext()).inflate(R.layout.item_destination,p,false); return new VH(v); }
        @Override public void onBindViewHolder(@NonNull VH h, int pos) {
            DestItem it = list.get(pos);
            h.tv.setText(it.city == null ? "" : it.city);
            bindImage(h.img, it.imageUrl, cache);

            h.itemView.setOnClickListener(v -> {
                int p = h.getAdapterPosition();
                if (p == RecyclerView.NO_POSITION) return;

                DestItem item = list.get(p);

//                android.widget.Toast.makeText(v.getContext(),
//                        "location_id = " + item.id, android.widget.Toast.LENGTH_SHORT).show();

                androidx.fragment.app.FragmentActivity fa =
                        (androidx.fragment.app.FragmentActivity) v.getContext();
                location_detail.newInstance(item.id)
                        .show(fa.getSupportFragmentManager(), "location_detail");
            });

        }
        @Override public int getItemCount(){ return list.size(); }
    }

    class HomeAdapter extends RecyclerView.Adapter<HomeAdapter.VH> {
        final ArrayList<HomeItem> list;


        final android.util.LruCache<String, Bitmap> cache =
                new android.util.LruCache<String, Bitmap>(
                        (int)(Runtime.getRuntime().maxMemory()/1024/8) // size theo KB
                ) {
                    @Override
                    protected int sizeOf(String key, Bitmap value) {
                        return value.getByteCount() / 1024;
                    }
                };

        HomeAdapter(ArrayList<HomeItem> l){ list=l; }

        class VH extends RecyclerView.ViewHolder implements View.OnClickListener {
            ImageView img; TextView tvName,tvDesc,tvPrice;
            VH(View v){
                super(v);
                img=v.findViewById(R.id.imgHome);
                tvName=v.findViewById(R.id.tvHome);
                tvDesc=v.findViewById(R.id.tvDescript);
                tvPrice=v.findViewById(R.id.tvPrice);
                v.setOnClickListener(this);
            }
            @Override public void onClick(View v) {
                int p = getAdapterPosition();
                if (p == RecyclerView.NO_POSITION) return;
                HomeItem item = list.get(p);

                android.content.Intent i = new android.content.Intent(v.getContext(), room_detail.class);
                i.putExtra("home_id", item.id);
                v.getContext().startActivity(i);
            }
        }

        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p,int t){
            View v=LayoutInflater.from(p.getContext()).inflate(R.layout.item_home,p,false);
            return new VH(v);
        }

        @Override public void onBindViewHolder(@NonNull VH h,int pos){
            HomeItem it=list.get(pos);
            h.tvName.setText(it.title==null?"":it.title);
            h.tvDesc.setText(it.desc==null?"":it.desc);
            h.tvPrice.setText(it.price==null?"":it.price);
            bindImage(h.img, it.imageUrl, cache);
        }

        @Override public int getItemCount(){ return list.size(); }
    }

    class HomestayAdapter extends RecyclerView.Adapter<HomestayAdapter.VH> {
        final ArrayList<HomestayItem> list; final LruCache<String,Bitmap> cache = new LruCache<>((int)(Runtime.getRuntime().maxMemory()/1024/16));
        HomestayAdapter(ArrayList<HomestayItem> l){ list=l; }
        class VH extends RecyclerView.ViewHolder { ImageView img; TextView tvName,tvCity;
            VH(View v){ super(v); img=v.findViewById(R.id.imgHomestay); tvName=v.findViewById(R.id.txtHomestayName); tvCity=v.findViewById(R.id.txtHomestayLocation); } }
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p,int t){ View v=LayoutInflater.from(p.getContext()).inflate(R.layout.item_homestay,p,false); return new VH(v); }
        @Override public void onBindViewHolder(@NonNull VH h,int pos){ HomestayItem it=list.get(pos); h.tvName.setText(it.name==null?"":it.name); h.tvCity.setText(it.city==null?"":it.city); bindImage(h.img,it.imageUrl,cache); }
        @Override public int getItemCount(){ return list.size(); }
    }

    /* ----------------- IMAGE LOADER DÙNG CHUNG ----------------- */
    private static void bindImage(ImageView view, String url, LruCache<String,Bitmap> cache){
        Bitmap b = cache.get(url);
        if (b != null) { view.setImageBitmap(b); }
        else { view.setImageDrawable(null); new ImgTask(view, url, cache).executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR); }
    }
    static class ImgTask extends AsyncTask<Void,Void,Bitmap>{
        private final ImageView target; private final String url; private final LruCache<String,Bitmap> cache;
        ImgTask(ImageView t,String u,LruCache<String,Bitmap> c){ target=t; url=u; cache=c; }
        @Override protected Bitmap doInBackground(Void... v){
            try { if (url==null || url.isEmpty()) return null;
                URLConnection c = new URL(url).openConnection(); c.setConnectTimeout(10000); c.setReadTimeout(10000);
                InputStream is = c.getInputStream(); Bitmap bm = BitmapFactory.decodeStream(is); is.close(); return bm;
            } catch (Exception e){ Log.e("IMG_DL","err "+url,e); return null; }
        }
        @Override protected void onPostExecute(Bitmap bm){ if (bm!=null){ cache.put(url,bm); target.setImageBitmap(bm); } }
    }
}