package com.example.myapplication;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.collection.LruCache;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;


public class room_detail extends AppCompatActivity
        implements DownloadRoomDetail.OnRoomDetailLoaded {

    /* ====== API ====== */
    private static final String BASE = "http://10.0.2.2:8080/bookingPHP/";
    private static final String API_ROOM_DETAIL = DownloadHomes.API_URL;
    private static final String API_FAV_CHECK   = BASE + "favorite_check.php";
    private static final String API_FAV_ADD     = BASE + "favorite_add.php";
    private static final String API_FAV_REMOVE  = BASE + "favorite_remove.php";
    private static final String API_REVIEW_ADD = BASE + "sections_add.php";

    /* ====== Views ====== */
    private ImageView backMain;
    private TextView txtHomestayName, txtDescription, txtRoomDescription, txtCapacity, txtRoomType, txtPrice;
    private ImageView imgMain, imgRoom;
    private RecyclerView recyclerReviews;

    // Tim + đặt phòng + bình luận
    private CardView heartOff;
    private CardView heartOn;
    private Button btnBook;
    private EditText edtReview;
    private Button btnSendReview;

    /* ====== Data ====== */
    private int homeId = -1;
    private boolean isFav = false;

    private ReviewAdapter reviewAdapter;
    private final ArrayList<ReviewItem> reviews = new ArrayList<>();
    private final LruCache<String, Bitmap> cache =
            new LruCache<>((int) (Runtime.getRuntime().maxMemory() / 1024 / 16));

    /* Nhận broadcast khi đăng nhập/đăng xuất */
    private final BroadcastReceiver authReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            updateAuthUI();
            if (currentUid() > 0) checkFavorite();
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_room_detail);

        // Map views
        backMain         = findViewById(R.id.backMain);
        txtHomestayName  = findViewById(R.id.txtHomestayName);
        txtDescription   = findViewById(R.id.txtDescription);
        imgMain          = findViewById(R.id.imgMain);
        imgRoom          = findViewById(R.id.imgRoom);
        txtRoomDescription = findViewById(R.id.txtRoomDescription);
        txtCapacity      = findViewById(R.id.txtCapacity);
        txtRoomType      = findViewById(R.id.txtRoomType);
        txtPrice         = findViewById(R.id.txtPrice);
        recyclerReviews  = findViewById(R.id.recyclerReviews);

        heartOff         = findViewById(R.id.heart1);
        heartOn          = findViewById(R.id.heart2);
        btnBook          = findViewById(R.id.btnBook);
        edtReview        = findViewById(R.id.edtReview);
        btnSendReview    = findViewById(R.id.btnSendReview);

        recyclerReviews.setLayoutManager(new LinearLayoutManager(this));
        reviewAdapter = new ReviewAdapter(reviews);
        recyclerReviews.setAdapter(reviewAdapter);

        backMain.setOnClickListener(v -> {
            startActivity(new Intent(room_detail.this, MainActivity.class));
            finish();
        });

        // Lấy home_id
        homeId = getIntent().getIntExtra("home_id", -1);
        if (homeId <= 0) {
            Toast.makeText(this, "Thiếu home_id", Toast.LENGTH_SHORT).show();
            finish(); return;
        }

        // Nút tim
        heartOff.setOnClickListener(v -> {
            if (currentUid() <= 0) {
                Toast.makeText(this, "Bạn cần đăng nhập để thêm yêu thích", Toast.LENGTH_SHORT).show();
                return;
            }
            addFavorite();
        });
        heartOn.setOnClickListener(v -> {
            if (currentUid() <= 0) return;
            removeFavorite();
        });

        // Nút đặt phòng
        btnBook.setOnClickListener(v -> openPayment());

        // Lần đầu cập nhật theo trạng thái đăng nhập
        updateAuthUI();

        // Tải chi tiết phòng + reviews
        new DownloadRoomDetail(this, this, homeId).execute();

        // Trạng thái tim
        if (currentUid() > 0) checkFavorite();


        //gửi comment
        btnSendReview.setOnClickListener(v -> sendReview());
    }

    @Override protected void onStart() {
        super.onStart();
        LocalBroadcastManager.getInstance(this)
                .registerReceiver(authReceiver, new IntentFilter("AUTH_CHANGED"));
    }

    @Override protected void onStop() {
        LocalBroadcastManager.getInstance(this).unregisterReceiver(authReceiver);
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        updateAuthUI();
    }

    /* =================== Chỉnh lại 1 vài giao diện khi đăng nhập =================== */
    private int currentUid() {
        return getSharedPreferences("auth", MODE_PRIVATE).getInt("auth_customer_id", -1);
    }

    private void updateAuthUI() {
        boolean loggedIn = currentUid() > 0;

        // Đặt phòng
        if (btnBook != null) btnBook.setVisibility(loggedIn ? View.VISIBLE : View.GONE);

        // Bình luận
        if (edtReview != null)   edtReview.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
        if (btnSendReview != null) btnSendReview.setVisibility(loggedIn ? View.VISIBLE : View.GONE);

        // Tim
        if (!loggedIn) {
            heartOff.setVisibility(View.GONE);
            heartOn.setVisibility(View.GONE);
        } else {
            heartOn.setVisibility(isFav ? View.VISIBLE : View.GONE);
            heartOff.setVisibility(isFav ? View.GONE : View.VISIBLE);
        }
    }

    /* =================== YÊU THÍCH =================== */

    private void checkFavorite() {
        new Thread(() -> {
            try {
                String url = API_FAV_CHECK + "?customer_id=" + currentUid() + "&home_id=" + homeId;
                String resp = httpGet(url);
                JSONObject o = new JSONObject(resp);
                boolean f = o.optInt("is_favorite", o.optBoolean("favorite") ? 1 : 0) == 1;
                isFav = f;
                runOnUiThread(this::updateAuthUI);
            } catch (Exception e) {
            }
        }).start();
    }

    private void addFavorite() {
        new Thread(() -> {
            String err = "";
            try {
                String body = "customer_id=" + currentUid() + "&home_id=" + homeId;
                String resp = httpPostForm(API_FAV_ADD, body);
                JSONObject o = new JSONObject(resp);
                if (!o.optBoolean("ok", false)) throw new Exception(o.optString("error", "Không thêm được"));
                isFav = true;
                runOnUiThread(() -> {
                    updateAuthUI();
                    Toast.makeText(this, "Đã thêm vào yêu thích", Toast.LENGTH_SHORT).show();
                });
                return;
            } catch (Exception e) { err = e.getMessage(); }

            String finalErr = err;
            runOnUiThread(() ->
                    Toast.makeText(this, "Không thêm được: " + finalErr, Toast.LENGTH_LONG).show());
        }).start();
    }

    private void removeFavorite() {
        new Thread(() -> {
            String err = "";
            try {
                String body = "customer_id=" + currentUid() + "&home_id=" + homeId;
                String resp = httpPostForm(API_FAV_REMOVE, body);
                JSONObject o = new JSONObject(resp);
                if (!o.optBoolean("ok", false)) throw new Exception(o.optString("error", "Không xoá được"));
                isFav = false;
                runOnUiThread(() -> {
                    updateAuthUI();
                    Toast.makeText(this, "Đã xoá khỏi yêu thích", Toast.LENGTH_SHORT).show();
                });
                return;
            } catch (Exception e) { err = e.getMessage(); }

            String finalErr = err;
            runOnUiThread(() ->
                    Toast.makeText(this, "Không xoá được: " + finalErr, Toast.LENGTH_LONG).show());
        }).start();
    }

    /* =================== Mở sang trang Payment  =================== */
    private void openPayment() {
        long price = 0L;
        try {
            price = Long.parseLong(txtPrice.getText().toString().replaceAll("\\D", ""));
        } catch (Exception ignore) {}

        Intent i = new Intent(this, payment.class);
        i.putExtra("home_id", homeId);
        i.putExtra("homestay_name", txtHomestayName.getText().toString());
        i.putExtra("homestay_location", txtDescription.getText().toString());
        i.putExtra("price", price);
        startActivity(i);
    }


    /* =================== Tải chi tiết phòng =================== */
    @Override
    public void onRoomLoaded(String json) {
        try {
            reviews.clear();
            String t = json == null ? "" : json.trim();

            if (t.startsWith("[")) {
                JSONArray rows = new JSONArray(t);
                if (rows.length() == 0) throw new Exception("Dữ liệu rỗng");

                JSONObject o = rows.getJSONObject(0);
                bindRoom(o);

                for (int i = 0; i < rows.length(); i++) {
                    JSONObject r = rows.getJSONObject(i);
                    String name = r.optString("customer_name", " ");
                    String text = r.optString("reviews", "");
                    if (!TextUtils.isEmpty(text)) reviews.add(new ReviewItem(name, text));
                }
            } else {
                JSONObject o = new JSONObject(t);
                bindRoom(o);

                String oneReview = o.optString("reviews", null);
                String oneName   = o.optString("customer_name", "");
                if (!TextUtils.isEmpty(oneReview)) reviews.add(new ReviewItem(oneName, oneReview));

                JSONArray rv = o.optJSONArray("reviews_list");
                if (rv != null) for (int i = 0; i < rv.length(); i++) {
                    JSONObject r = rv.optJSONObject(i);
                    if (r == null) continue;
                    reviews.add(new ReviewItem(
                            r.optString("customer_name",""),
                            r.optString("reviews","")
                    ));
                }
            }
            reviewAdapter.notifyDataSetChanged();

        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Không đọc được reviews", Toast.LENGTH_SHORT).show();
        }
    }

    private void bindRoom(JSONObject o) {
        txtHomestayName.setText(o.optString("homestay_name",""));
        txtDescription.setText(o.optString("description",""));

        String mainImg = o.optString("image","");
        String roomImg = o.optString("home_image","");
        if (!TextUtils.isEmpty(mainImg) && !mainImg.startsWith("http")) mainImg = BASE + mainImg;
        if (!TextUtils.isEmpty(roomImg) && !roomImg.startsWith("http")) roomImg = BASE + roomImg;
        loadImage(mainImg, imgMain);
        loadImage(roomImg, imgRoom);

        txtRoomDescription.setText(o.optString("home_description",""));
        txtCapacity.setText(o.optString("capacity",""));
        txtRoomType.setText(o.optString("home_type",""));
        txtPrice.setText(formatVND(o.optString("price","")));
    }

    @Override public void onRoomError(Exception e) {
        Toast.makeText(this, "Lỗi tải dữ liệu: " + e.getMessage(), Toast.LENGTH_LONG).show();
    }

    /* =================== Utils =================== */
    private String formatVND(String s){
        try { long p = Long.parseLong(s.replaceAll("\\D","")); return p + " VNĐ/Đêm"; }
        catch (Exception e){ return s; }
    }

    private void loadImage(String url, ImageView view){
        if (TextUtils.isEmpty(url)) { view.setImageDrawable(null); return; }
        Bitmap b = cache.get(url);
        if (b != null) { view.setImageBitmap(b); return; }
        new AsyncTask<Void,Void,Bitmap>(){
            @Override protected Bitmap doInBackground(Void... v){
                try{
                    URLConnection c = new URL(url).openConnection();
                    c.setConnectTimeout(10000); c.setReadTimeout(10000);
                    InputStream is = c.getInputStream();
                    Bitmap bm = BitmapFactory.decodeStream(is); is.close(); return bm;
                }catch(Exception e){ return null; }
            }
            @Override protected void onPostExecute(Bitmap bm){
                if (bm != null) { cache.put(url, bm); view.setImageBitmap(bm); }
            }
        }.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
    }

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

    private static String httpPostForm(String url, String body) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setRequestMethod("POST");
        con.setDoOutput(true);
        con.setConnectTimeout(10000); con.setReadTimeout(10000);
        con.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
        java.io.OutputStream os = con.getOutputStream();
        os.write(body.getBytes("UTF-8")); os.flush(); os.close();
        int code = con.getResponseCode();
        java.io.InputStream is = (code>=200 && code<300) ? con.getInputStream() : con.getErrorStream();
        java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(is,"UTF-8"));
        StringBuilder sb = new StringBuilder(); String line;
        while((line=br.readLine())!=null) sb.append(line);
        br.close();
        return sb.toString();
    }

    /* --------- Reviews list --------- */
    static class ReviewItem { final String name, text; ReviewItem(String n, String t){ name=n; text=t; } }

    private void sendReview() {
        int uid = currentUid();
        if (uid <= 0) {
            Toast.makeText(this, "Bạn cần đăng nhập để bình luận", Toast.LENGTH_SHORT).show();
            return;
        }
        String text = edtReview.getText().toString().trim();
        if (text.length() < 2) {
            Toast.makeText(this, "Nội dung quá ngắn", Toast.LENGTH_SHORT).show();
            return;
        }

        btnSendReview.setEnabled(false);

        new Thread(() -> {
            String err = null;
            try {
                String body = "customer_id=" + uid
                        + "&home_id=" + homeId
                        + "&reviews=" + java.net.URLEncoder.encode(text, "UTF-8");
                String resp = httpPostForm(API_REVIEW_ADD, body);

                org.json.JSONObject o = new org.json.JSONObject(resp);
                if (!o.optBoolean("ok", false)) {
                    err = o.optString("error", "Không gửi được đánh giá");
                } else {
                    String name = getSharedPreferences("auth", MODE_PRIVATE)
                            .getString("auth_customer_name", "");
                    runOnUiThread(() -> {
                        // Thêm vào danh sách, cập nhật UI
                        reviews.add(0, new ReviewItem(name, text));
                        reviewAdapter.notifyItemInserted(0);
                        recyclerReviews.scrollToPosition(0);
                        edtReview.setText("");
                        Toast.makeText(room_detail.this, "Đã gửi đánh giá", Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (Exception e) {
                err = e.getMessage();
            }

            String finalErr = err;
            runOnUiThread(() -> {
                btnSendReview.setEnabled(true);
                if (finalErr != null) {
                    // Nếu thấy DOCTYPE HTML ở đây => PHP không trả JSON đúng
                    Toast.makeText(room_detail.this, "Không gửi được: " + finalErr, Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    class ReviewAdapter extends RecyclerView.Adapter<ReviewAdapter.VH> {
        final ArrayList<ReviewItem> list;
        ReviewAdapter(ArrayList<ReviewItem> l){ list=l; }

        class VH extends RecyclerView.ViewHolder {
            TextView tvName, tvText;
            VH(View v){
                super(v);
                tvName = v.findViewById(R.id.tvReviewer);
                tvText = v.findViewById(R.id.tvReview);
            }
        }

        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t){
            View v = getLayoutInflater().inflate(R.layout.item_reviews, p, false);
            return new VH(v);
        }

        @Override public void onBindViewHolder(@NonNull VH h, int pos){
            ReviewItem it = list.get(pos);
            h.tvName.setText("null".equals(it.name) ? "" : it.name);
            h.tvText.setText("null".equals(it.text) ? "Không có đánh giá nào." : it.text);
        }

        @Override public int getItemCount(){ return list.size(); }
    }
}
