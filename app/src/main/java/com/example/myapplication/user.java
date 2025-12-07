package com.example.myapplication;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.collection.LruCache;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;

/** Màn hình hồ sơ người dùng + Yêu thích + Hóa đơn */
public class user extends AppCompatActivity {

    /* ========= API ========= */
    private static final String BASE           = "http://10.0.2.2:8080/bookingPHP/";
    private static final String API_CUSTOMER   = BASE + "customers.php";
    private static final String API_FAVORITES  = BASE + "favorite.php?id=";
    private static final String API_BILLS      = BASE + "bill.php?id=";
    private static final String API_UPLOAD_AVA = BASE + "upload_avatar.php";

    /* ========= Views ========= */
    private ImageView ivAvatar;
    private TextView  tvName, tvDob, tvPhone, tvEmail;
    private Button    btnEdit;
    private RecyclerView rvFav, rvBooked;

    /* ========= Data & Adapters ========= */
    private final ArrayList<HomeCard> favList  = new ArrayList<>();
    private final ArrayList<BillItem> billList = new ArrayList<>();
    private HomeAdapter favAdapter;
    private BillAdapter billAdapter;

    /* ========= User state ========= */
    private int customerId = -1; // -1: chưa đăng nhập
    private String curName="", curEmail="", curPhone="", curDob="", curAvatar="";

    /* ========= Image cache ========= */
    private final LruCache<String, Bitmap> imgCache =
            new LruCache<>((int)(Runtime.getRuntime().maxMemory()/1024/8));

    /* ========= Pick image ========= */
    private Uri pickedAvatarUri = null;
    private ImageView currentAvatarPreview = null;
    private ActivityResultLauncher<String> pickImageLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user);

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        NavHelper.setup(bottomNav, this, R.id.nav_profile);

        // Map views
        ivAvatar = findViewById(R.id.ivAvatar);
        tvName   = findViewById(R.id.tvName);
        tvDob    = findViewById(R.id.tvDob);
        tvPhone  = findViewById(R.id.tvPhone);
        tvEmail  = findViewById(R.id.tvEmail);
        btnEdit  = findViewById(R.id.btnEdit);
        rvFav    = findViewById(R.id.rvRooms);
        rvBooked = findViewById(R.id.rvOrdRooms);

        // RecyclerView trượt ngang
        rvFav.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvBooked.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvFav.setHasFixedSize(true);
        rvBooked.setHasFixedSize(true);

        favAdapter  = new HomeAdapter(favList);
        billAdapter = new BillAdapter(billList);
        rvFav.setAdapter(favAdapter);
        rvBooked.setAdapter(billAdapter);

        // Đăng ký launcher chọn ảnh
        pickImageLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        pickedAvatarUri = uri;
                        if (currentAvatarPreview != null) currentAvatarPreview.setImageURI(uri);
                    }
                }
        );

        // Lấy id người dùng (đã login) nếu có
        int loggedId = getSharedPreferences("auth", MODE_PRIVATE)
                .getInt("auth_customer_id", -1);
        customerId = getIntent().getIntExtra("customer_id", loggedId);

        // Ẩn/hiện nút Chỉnh sửa
        btnEdit.setVisibility(customerId > 0 ? Button.VISIBLE : Button.GONE);
        btnEdit.setOnClickListener(v -> showEditDialog());

        // Tải thông tin user (customers.php)
        String customerUrl = (customerId > 0) ? API_CUSTOMER + "?id=" + customerId : API_CUSTOMER;
        new DownloadCustomersTask(customerUrl).execute();

        // Tải Yêu thích + Hóa đơn
        if (customerId > 0) {
            new FetchFavoritesTask(API_FAVORITES + customerId).execute();
            new FetchBillsTask(API_BILLS + customerId).execute();
        }
    }

    /* ======================= Chỉnh sửa + Upload avatar ======================= */

    private void showEditDialog() {
        if (customerId <= 0) {
            Toast.makeText(this, "Bạn chưa đăng nhập", Toast.LENGTH_SHORT).show();
            return;
        }

        // Layout dọc
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, 0);

        // Ảnh avatar preview (chạm để chọn)
        ImageView ivPick = new ImageView(this);
        ivPick.setAdjustViewBounds(true);
        ivPick.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ivPick.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                (int) (180 * getResources().getDisplayMetrics().density / 3.0)));
        if (!TextUtils.isEmpty(curAvatar)) {
            loadImage(fixUrl(curAvatar), ivPick);
        }
        currentAvatarPreview = ivPick;
        ivPick.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        box.addView(ivPick);

        // Các ô nhập khác
        final android.widget.EditText edName  = makeEd("Họ tên",  curName);
        final android.widget.EditText edEmail = makeEd("Email",   curEmail);
        final android.widget.EditText edPhone = makeEd("SĐT",     curPhone);
        final android.widget.EditText edDob   = makeEd("Ngày sinh (YYYY-MM-DD)", curDob);

        box.addView(edName); box.addView(edEmail); box.addView(edPhone); box.addView(edDob);

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Chỉnh sửa thông tin")
                .setView(box)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Lưu", (d, w) -> {
                    String n  = edName.getText().toString().trim();
                    String em = edEmail.getText().toString().trim();
                    String ph = edPhone.getText().toString().trim();
                    String dob= edDob.getText().toString().trim();

                    if (pickedAvatarUri != null) {
                        uploadImage(pickedAvatarUri, (serverPath, error) -> {
                            if (serverPath != null) {
                                proceedUpdate(n, em, ph, dob, serverPath);
                            } else {
                                Toast.makeText(user.this, "Upload ảnh lỗi: " + error, Toast.LENGTH_LONG).show();
                            }
                        });
                    } else {
                        proceedUpdate(n, em, ph, dob, curAvatar);
                    }
                })
                .show();
    }

    private android.widget.EditText makeEd(String hint, String value) {
        android.widget.EditText e = new android.widget.EditText(this);
        e.setHint(hint); e.setText(value); e.setSingleLine(true);
        return e;
    }

    interface UploadCallback { void onDone(String serverPath, String error); }

    private void uploadImage(Uri uri, UploadCallback cb) {
        new AsyncTask<Uri, Void, String>() {
            String err;

            @Override protected String doInBackground(Uri... p) {
                try {
                    String boundary = "----AndroidFormBoundary" + System.currentTimeMillis();
                    URL url = new URL(API_UPLOAD_AVA);
                    HttpURLConnection con = (HttpURLConnection) url.openConnection();
                    con.setDoOutput(true);
                    con.setRequestMethod("POST");
                    con.setConnectTimeout(15000);
                    con.setReadTimeout(15000);
                    con.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

                    java.io.OutputStream os = con.getOutputStream();
                    java.io.DataOutputStream dos = new java.io.DataOutputStream(os);

                    String mime = getContentResolver().getType(uri);
                    if (mime == null) mime = "image/jpeg";
                    String ext = mime.substring(mime.lastIndexOf('/') + 1);
                    String filename = "avatar." + ext;

                    // header
                    dos.writeBytes("--" + boundary + "\r\n");
                    dos.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n");
                    dos.writeBytes("Content-Type: " + mime + "\r\n\r\n");

                    // file bytes
                    java.io.InputStream is = getContentResolver().openInputStream(uri);
                    byte[] buf = new byte[8192]; int len;
                    while ((len = is.read(buf)) != -1) dos.write(buf, 0, len);
                    is.close();

                    // end
                    dos.writeBytes("\r\n--" + boundary + "--\r\n");
                    dos.flush(); dos.close();

                    int code = con.getResponseCode();
                    java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(
                            (code>=200 && code<300)? con.getInputStream() : con.getErrorStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder(); String line;
                    while((line=br.readLine())!=null) sb.append(line);
                    br.close();

                    String resp = sb.toString().trim();
                    JSONObject o = new JSONObject(resp);
                    if (!o.optBoolean("ok", false)) {
                        err = o.optString("error", "upload failed");
                        return null;
                    }
                    return o.optString("path", null);
                } catch (Exception e) {
                    err = e.getMessage();
                    return null;
                }
            }

            @Override protected void onPostExecute(String path) {
                if (cb != null) cb.onDone(path, err);
            }
        }.execute(uri);
    }

    private void proceedUpdate(String n, String em, String ph, String dob, String avatarPath) {
        new UpdateCustomerTask(this, (ok, msg) -> {
            if (ok) {
                curName = n; curEmail = em; curPhone = ph; curDob = dob; curAvatar = avatarPath;

                tvName.setText("Họ và tên: " + n);
                tvEmail.setText("Email: " + em);
                tvPhone.setText("Liên hệ: " + ph);
                tvDob.setText("Ngày sinh: " + dob);

                loadImage(fixUrl(avatarPath), ivAvatar);
                pickedAvatarUri = null;
                Toast.makeText(user.this, "Đã lưu thông tin", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(user.this, "Lỗi lưu: " + msg, Toast.LENGTH_LONG).show();
            }
        }).execute(customerId, n, em, ph, dob, avatarPath==null?"":avatarPath);
    }

    /* ======================= AsyncTask: Tải thông tin User ======================= */
    private class DownloadCustomersTask extends AsyncTask<Void, Void, String> {
        private final String url;
        private android.app.ProgressDialog pd;

        DownloadCustomersTask(String url){ this.url = url; }

        @Override protected void onPreExecute() {
            pd = new android.app.ProgressDialog(user.this);
            pd.setTitle("Waiting");
            pd.setMessage("Loading profile...");
            pd.setCancelable(false);
            pd.show();
        }

        @Override protected String doInBackground(Void... voids) {
            try { return httpGet(url); }
            catch (Exception e) { return null; }
        }

        @Override protected void onPostExecute(String json) {
            if (pd!=null && pd.isShowing()) pd.dismiss();
            if (TextUtils.isEmpty(json)) return;
            try {
                JSONObject root = new JSONObject(json);
                JSONObject u = root.optJSONObject("customer");
                if (u == null) u = root;
                bindUser(u);
            } catch (Exception ignore) {}
        }
    }

    /* ======================= AsyncTask: Yêu thích ======================= */
    private class FetchFavoritesTask extends AsyncTask<Void,Void,String>{
        private final String url;
        FetchFavoritesTask(String url){ this.url = url; }

        @Override protected String doInBackground(Void... v){
            try { return httpGet(url); } catch(Exception e){ return null; }
        }

        @Override protected void onPostExecute(String json){
            favList.clear();
            try {
                if (json != null && !json.trim().isEmpty()) {
                    Object tok = new JSONTokener(json.trim()).nextValue();
                    JSONArray arr = null;

                    if (tok instanceof JSONArray) {
                        arr = (JSONArray) tok;
                    } else if (tok instanceof JSONObject) {
                        JSONObject obj = (JSONObject) tok;
                        if (obj.has("favorites"))      arr = obj.optJSONArray("favorites");
                        else if (obj.has("data"))      arr = obj.optJSONArray("data");
                        else if (obj.has("items"))     arr = obj.optJSONArray("items");
                        else if (obj.has("result"))    arr = obj.optJSONArray("result");
                    }

                    if (arr != null) {
                        for (int i=0;i<arr.length();i++){
                            JSONObject o = arr.optJSONObject(i);
                            if (o==null) continue;
                            int id       = o.optInt("home_id");
                            String name  = o.optString("homestay_name", o.optString("homestay_description",""));
                            String desc  = o.optString("home_description", o.optString("description",""));
                            String img   = o.optString("home_image", o.optString("image",""));
                            String price = o.optString("price","");
                            favList.add(new HomeCard(id, name, desc, img, price));
                        }
                    }
                }
            } catch (Exception ignore) {}
            favAdapter.notifyDataSetChanged();
        }
    }

    /* ======================= AsyncTask: Hóa đơn ======================= */
    private class FetchBillsTask extends AsyncTask<Void,Void,String>{
        private final String url;
        FetchBillsTask(String url){ this.url=url; }

        @Override protected String doInBackground(Void... v){
            try { return httpGet(url); } catch(Exception e){ return null; }
        }

        @Override protected void onPostExecute(String json){
            billList.clear();
            try {
                if (json != null && !json.trim().isEmpty()) {
                    Object tok = new JSONTokener(json.trim()).nextValue();
                    JSONArray arr = null;

                    if (tok instanceof JSONArray) {
                        arr = (JSONArray) tok;
                    } else if (tok instanceof JSONObject) {
                        JSONObject obj = (JSONObject) tok;
                        if (obj.has("bills"))       arr = obj.optJSONArray("bills");
                        else if (obj.has("data"))   arr = obj.optJSONArray("data");
                        else if (obj.has("items"))  arr = obj.optJSONArray("items");
                        else if (obj.has("result")) arr = obj.optJSONArray("result");
                    }

                    if (arr != null) {
                        for (int i=0;i<arr.length();i++){
                            JSONObject o = arr.optJSONObject(i);
                            if (o==null) continue;
                            int billId   = o.optInt("bill_id");
                            int homeId   = o.optInt("home_id");
                            String name  = o.optString("homestay_description","");
                            String img   = o.optString("home_image", o.optString("image",""));
                            String ci    = o.optString("check_in_date","");
                            String co    = o.optString("check_out_date","");
                            String total = o.optString("total_price", o.optString("price",""));
                            billList.add(new BillItem(billId, homeId, name, img, ci, co, total));
                        }
                    }
                }
            } catch (Exception ignore) {}
            billAdapter.notifyDataSetChanged();
        }
    }

    /* ======================= Bind user lên UI ======================= */
    private void bindUser(JSONObject u) {
        curName   = u.optString("customer_name", "");
        curEmail  = u.optString("email", "");
        curPhone  = u.optString("sdt", "");
        curDob    = u.optString("ngaysinh", "");
        curAvatar = u.optString("avatar", "");

        tvName.setText("Họ và tên: " + curName);
        tvEmail.setText("Email: "   + curEmail);
        tvPhone.setText("Liên hệ: " + curPhone);
        tvDob.setText("Ngày sinh: " + curDob);

        loadImage(fixUrl(curAvatar), ivAvatar);
    }

    /* ======================= Models & Adapters ======================= */

    /** Card cho danh sách yêu thích (dùng item_home.xml) */
    static class HomeCard {
        final int id; final String title, desc, img, price;
        HomeCard(int id, String title, String desc, String img, String price){
            this.id=id; this.title=title; this.desc=desc; this.img=img; this.price=price;
        }
    }

    class HomeAdapter extends RecyclerView.Adapter<HomeAdapter.VH> {
        final ArrayList<HomeCard> list;
        HomeAdapter(ArrayList<HomeCard> l){ list=l; }

        class VH extends RecyclerView.ViewHolder {
            ImageView img; TextView tvName, tvDesc, tvPrice;
            VH(android.view.View v){
                super(v);
                img    = v.findViewById(R.id.imgHome);
                tvName = v.findViewById(R.id.tvHome);
                tvDesc = v.findViewById(R.id.tvDescript);
                tvPrice= v.findViewById(R.id.tvPrice);
                v.setOnClickListener(view -> {
                    int pos = getAdapterPosition();
                    if (pos==RecyclerView.NO_POSITION) return;
                    HomeCard it = list.get(pos);
                    Intent i = new Intent(user.this, room_detail.class);
                    i.putExtra("home_id", it.id);
                    startActivity(i);
                });
            }
        }

        @NonNull @Override public VH onCreateViewHolder(@NonNull android.view.ViewGroup p, int t){
            android.view.View v = android.view.LayoutInflater.from(p.getContext())
                    .inflate(R.layout.item_home, p, false);
            return new VH(v);
        }

        @Override public void onBindViewHolder(@NonNull VH h, int pos){
            HomeCard it = list.get(pos);
            h.tvName.setText(it.title);
            h.tvDesc.setText(it.desc);
            h.tvPrice.setText(TextUtils.isEmpty(it.price) ? "" : it.price + " VNĐ/Đêm");
            loadImage(fixUrl(it.img), h.img);
        }

        @Override public int getItemCount(){ return list.size(); }
    }

    /** Item hóa đơn (dùng item_bill.xml) */
    static class BillItem {
        final int billId, homeId;
        final String homestayName, image, checkIn, checkOut, totalPrice;
        BillItem(int billId, int homeId, String name, String image, String ci, String co, String totalPrice){
            this.billId=billId; this.homeId=homeId; this.homestayName=name; this.image=image;
            this.checkIn=ci; this.checkOut=co; this.totalPrice=totalPrice;
        }
    }

    class BillAdapter extends RecyclerView.Adapter<BillAdapter.VH> {
        final ArrayList<BillItem> list;
        BillAdapter(ArrayList<BillItem> l){ list=l; }

        class VH extends RecyclerView.ViewHolder {
            ImageView img; TextView tvName, tvDates, tvPrice;
            VH(android.view.View v){
                super(v);
                img      = v.findViewById(R.id.imgBill);
                tvName   = v.findViewById(R.id.tvBillHomestay);
                tvDates  = v.findViewById(R.id.tvBillDates);
                tvPrice  = v.findViewById(R.id.tvBillPrice);

                v.setOnClickListener(view -> {
                    int pos = getAdapterPosition();
                    if (pos==RecyclerView.NO_POSITION) return;
                    BillItem it = list.get(pos);
                    Intent i = new Intent(user.this, room_detail.class);
                    i.putExtra("home_id", it.homeId);
                    startActivity(i);
                });
            }
        }

        @NonNull @Override public VH onCreateViewHolder(@NonNull android.view.ViewGroup p, int t){
            android.view.View v = android.view.LayoutInflater.from(p.getContext())
                    .inflate(R.layout.item_bill, p, false);
            return new VH(v);
        }

        @Override public void onBindViewHolder(@NonNull VH h, int pos){
            BillItem it = list.get(pos);
            h.tvName.setText(it.homestayName);
            h.tvDates.setText(formatDates(it.checkIn, it.checkOut));
            h.tvPrice.setText(TextUtils.isEmpty(it.totalPrice) ? "" : it.totalPrice + " VNĐ");
            loadImage(fixUrl(it.image), h.img);
        }

        @Override public int getItemCount(){ return list.size(); }
    }

    /* ======================= Helpers ======================= */

    private static String httpGet(String url) throws Exception {
        URLConnection c = new URL(url).openConnection();
        c.setConnectTimeout(10000); c.setReadTimeout(10000);
        java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(c.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder(); String line;
        while((line=br.readLine())!=null) sb.append(line);
        br.close();
        String json = sb.toString();
        if (json.startsWith("\uFEFF")) json = json.substring(1);
        return json.trim();
    }

    private String fixUrl(String u){
        if (TextUtils.isEmpty(u)) return "";
        return u.startsWith("http") ? u : BASE + u;
    }

    private String formatDates(String ci, String co){
        if (TextUtils.isEmpty(ci) && TextUtils.isEmpty(co)) return "—";
        if (TextUtils.isEmpty(ci)) return co;
        if (TextUtils.isEmpty(co)) return ci;
        return ci + " → " + co;
    }

    private void loadImage(String url, ImageView target){
        if (TextUtils.isEmpty(url)) { target.setImageDrawable(null); return; }
        Bitmap cached = imgCache.get(url);
        if (cached != null) { target.setImageBitmap(cached); return; }

        new AsyncTask<Void, Void, Bitmap>() {
            @Override protected Bitmap doInBackground(Void... v) {
                try {
                    URLConnection c = new URL(url).openConnection();
                    c.setConnectTimeout(10000); c.setReadTimeout(10000);
                    try (InputStream is = c.getInputStream()) {
                        return BitmapFactory.decodeStream(is);
                    }
                } catch (Exception e) { return null; }
            }
            @Override protected void onPostExecute(Bitmap bm) {
                if (bm != null) { imgCache.put(url, bm); target.setImageBitmap(bm); }
            }
        }.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
    }
}
