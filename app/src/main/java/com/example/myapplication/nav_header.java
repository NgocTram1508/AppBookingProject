package com.example.myapplication;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.collection.LruCache;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.navigation.NavigationView;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;

public class nav_header{
    private static final String BASE = "http://10.0.2.2:8080/bookingPHP/";
    private static final String API_CUSTOMER = BASE + "customers.php";
    private static final String API_LOGIN    = BASE + "login.php";
    private static final String API_REGISTER = BASE + "register.php";

    private final Activity activity;
    private final View header;

    private ImageView ivUser;
    private TextView hello;
    private Button btnLogin, btnRegister, btnLogout;

    private final LruCache<String, Bitmap> cache =
            new LruCache<>((int)(Runtime.getRuntime().maxMemory() / 1024 / 8));

    public nav_header(Activity activity, NavigationView nav) {
        this.activity = activity;
        this.header = nav.getHeaderView(0);
        bindViews();
        refreshHeader();
        hookButtons();
    }

    private void bindViews() {
        ivUser = header.findViewById(R.id.ivUser);
        hello  = header.findViewById(R.id.hello);
        btnLogin    = header.findViewById(R.id.btnLogin);
        btnRegister = header.findViewById(R.id.btnRegister);
        btnLogout   = header.findViewById(R.id.btnLogout);
    }


    private void hookButtons() {
        btnLogin.setOnClickListener(v -> showLoginDialog());
        btnRegister.setOnClickListener(v -> showRegisterDialog());
        btnLogout.setOnClickListener(v -> confirmLogout());
    }

    /** Làm mới header */
    public void refreshHeader() {
        int uid = activity.getSharedPreferences("auth", Activity.MODE_PRIVATE)
                .getInt("auth_customer_id", -1);

        if (uid > 0) {

            new Thread(() -> {
                try {
                    String json = httpGet(API_CUSTOMER + "?id=" + uid);
                    if (TextUtils.isEmpty(json)) throw new Exception("Empty");
                    JSONObject root = new JSONObject(json);
                    JSONObject u = root.optJSONObject("customer");
                    if (u == null) u = root;
                    String name   = u.optString("customer_name", "");
                    String avatar = u.optString("avatar", "");


                    activity.getSharedPreferences("auth", Activity.MODE_PRIVATE)
                            .edit()
                            .putString("auth_customer_name", name)
                            .putString("auth_avatar", avatar)
                            .apply();

                    String finalName = name;
                    String finalAvatar = avatarUrlFix(avatar);

                    activity.runOnUiThread(() -> {
                        hello.setText(TextUtils.isEmpty(finalName) ? "Xin chào!" : "Xin chào, " + finalName);
                        loadImage(finalAvatar, ivUser);
                        btnLogin.setVisibility(View.GONE);
                        btnRegister.setVisibility(View.GONE);
                        btnLogout.setVisibility(View.VISIBLE);
                    });
                } catch (Exception e) {
                    String name = activity.getSharedPreferences("auth", Activity.MODE_PRIVATE)
                            .getString("auth_customer_name", "");
                    String avatar = avatarUrlFix(activity.getSharedPreferences("auth", Activity.MODE_PRIVATE)
                            .getString("auth_avatar", ""));
                    activity.runOnUiThread(() -> {
                        hello.setText(TextUtils.isEmpty(name) ? "Xin chào!" : "Xin chào, " + name);
                        loadImage(avatar, ivUser);
                        btnLogin.setVisibility(View.GONE);
                        btnRegister.setVisibility(View.GONE);
                    });
                }
            }).start();

        } else {
            hello.setText("Bạn chưa đăng nhập");
            ivUser.setImageResource(R.drawable.ava); // avatar mặc định
            btnLogin.setVisibility(View.VISIBLE);
            btnRegister.setVisibility(View.VISIBLE);
            btnLogout.setVisibility(View.GONE);
        }
    }

    /* ======================= LOGIN ======================= */
    public void showLoginDialog() {
        View view = LayoutInflater.from(activity).inflate(R.layout.activity_login, null);
        EditText edtEmail = view.findViewById(R.id.edtEmail);
        EditText edtPass  = view.findViewById(R.id.edtPass);
        TextView tvGoRegister = view.findViewById(R.id.tvGoRegister);
        Button btnOk = view.findViewById(R.id.btnLogin);

        AlertDialog dlg = new AlertDialog.Builder(activity)
                .setView(view).setCancelable(true).create();

        btnOk.setOnClickListener(v -> {
            String email = edtEmail.getText().toString().trim();
            String pass  = edtPass.getText().toString().trim();
            if (email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(activity, "Nhập email và mật khẩu", Toast.LENGTH_SHORT).show();
                return;
            }
            doLogin(dlg, email, pass);
        });

        tvGoRegister.setOnClickListener(v -> {
            dlg.dismiss();
            showRegisterDialog();
        });

        dlg.show();
    }

    private void doLogin(AlertDialog dlg, String email, String pass) {
        ProgressDialog pd = new ProgressDialog(activity);
        pd.setMessage("Đang đăng nhập...");
        pd.setCancelable(false);
        pd.show();

        new Thread(() -> {
            String err = "";
            try {
                String body = "email=" + encode(email) + "&password=" + encode(pass);
                String resp = httpPostForm(API_LOGIN, body);

                JSONObject o = new JSONObject(resp);
                boolean ok = o.optBoolean("ok", false);
                if (!ok) throw new Exception(o.optString("error","Đăng nhập thất bại"));

                int id = o.optInt("customer_id", -1);
                String name = o.optString("customer_name", "");
                String avatar = o.optString("avatar", "");

                activity.getSharedPreferences("auth", Activity.MODE_PRIVATE)
                        .edit()
                        .putInt("auth_customer_id", id)
                        .putString("auth_customer_name", name)
                        .putString("auth_avatar", avatar)
                        .apply();

                activity.runOnUiThread(() -> {
                    pd.dismiss();
                    if (dlg.isShowing()) dlg.dismiss();
                    Toast.makeText(activity, "Đăng nhập thành công", Toast.LENGTH_SHORT).show();
                    refreshHeader();
                });
                return;
            } catch (Exception e) { err = e.getMessage(); }

            String finalErr = err;
            activity.runOnUiThread(() -> {
                pd.dismiss();
                Toast.makeText(activity, "Lỗi: " + finalErr, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    /* ======================= REGISTER ======================= */
    public void showRegisterDialog() {
        View view = LayoutInflater.from(activity).inflate(R.layout.activity_register, null);
        EditText edtName  = view.findViewById(R.id.edtRName);
        EditText edtEmail = view.findViewById(R.id.edtREmail);
        EditText edtPass  = view.findViewById(R.id.edtRPass);
        EditText edtPhone = view.findViewById(R.id.edtRPhone);
        EditText edtDob   = view.findViewById(R.id.edtRBoD);
        Button btnRegister = view.findViewById(R.id.btnRegister);
        TextView tvGoLogin = view.findViewById(R.id.tvGoLogin);

        AlertDialog dlg = new AlertDialog.Builder(activity)
                .setView(view).setCancelable(true).create();

        btnRegister.setOnClickListener(v -> {
            String name  = edtName.getText().toString().trim();
            String email = edtEmail.getText().toString().trim();
            String pass  = edtPass.getText().toString().trim();
            String phone = edtPhone.getText().toString().trim();
            String dob   = edtDob.getText().toString().trim();
            if (name.isEmpty() || email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(activity, "Nhập đủ tên, email, mật khẩu", Toast.LENGTH_SHORT).show();
                return;
            }
            doRegister(dlg, name, email, pass, phone, dob);
        });

        tvGoLogin.setOnClickListener(v -> {
            dlg.dismiss();
            showLoginDialog();
        });

        dlg.show();
    }

    private void doRegister(AlertDialog dlg, String name, String email, String pass, String phone, String dob) {
        ProgressDialog pd = new ProgressDialog(activity);
        pd.setMessage("Đang đăng ký...");
        pd.setCancelable(false);
        pd.show();

        new Thread(() -> {
            String err = "";
            try {
                String body = "customer_name=" + encode(name)
                        + "&email=" + encode(email)
                        + "&password=" + encode(pass)
                        + "&sdt=" + encode(phone)
                        + "&ngaysinh=" + encode(dob);
                String resp = httpPostForm(API_REGISTER, body);

                JSONObject o = new JSONObject(resp);
                boolean ok = o.optBoolean("ok", false);
                if (!ok) throw new Exception(o.optString("error","Đăng ký thất bại"));

                int id = o.optInt("customer_id", -1);
                String rname = o.optString("customer_name", name);
                String avatar= o.optString("avatar", "");

                // auto-login sau khi đăng ký
                activity.getSharedPreferences("auth", Activity.MODE_PRIVATE)
                        .edit()
                        .putInt("auth_customer_id", id)
                        .putString("auth_customer_name", rname)
                        .putString("auth_avatar", avatar)
                        .apply();

                activity.runOnUiThread(() -> {
                    pd.dismiss();
                    if (dlg.isShowing()) dlg.dismiss();
                    Toast.makeText(activity, "Đăng ký thành công", Toast.LENGTH_SHORT).show();
                    refreshHeader();
                });
                return;
            } catch (Exception e) { err = e.getMessage(); }

            String finalErr = err;
            activity.runOnUiThread(() -> {
                pd.dismiss();
                Toast.makeText(activity, "Lỗi: " + finalErr, Toast.LENGTH_LONG).show();
            });
        }).start();
    }


    private static String encode(String s) throws Exception {
        return java.net.URLEncoder.encode(s, "UTF-8");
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

    private String avatarUrlFix(String u){
        return (!TextUtils.isEmpty(u) && !u.startsWith("http")) ? (BASE + u) : u;
    }

    private void loadImage(String url, ImageView target){
        if (TextUtils.isEmpty(url)) { target.setImageResource(R.drawable.ava); return; }
        Bitmap cached = cache.get(url);
        if (cached != null) { target.setImageBitmap(cached); return; }
        new Thread(() -> {
            try {
                URLConnection c = new URL(url).openConnection();
                c.setConnectTimeout(10000); c.setReadTimeout(10000);
                try (InputStream is = c.getInputStream()) {
                    Bitmap bm = BitmapFactory.decodeStream(is);
                    if (bm != null) {
                        cache.put(url, bm);
                        activity.runOnUiThread(() -> target.setImageBitmap(bm));
                    }
                }
            } catch (Exception ignore){}
        }).start();
    }

    private void confirmLogout() {
        new AlertDialog.Builder(activity)
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc muốn đăng xuất?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Đăng xuất", (d, w) -> signOut())
                .show();
    }

    private void signOut() {
        activity.getSharedPreferences("auth", Activity.MODE_PRIVATE)
                .edit()
                .remove("auth_customer_id")
                .remove("auth_customer_name")
                .remove("auth_avatar")
                .apply();

        // Báo cho toàn app
        androidx.localbroadcastmanager.content.LocalBroadcastManager
                .getInstance(activity)
                .sendBroadcast(new android.content.Intent("AUTH_CHANGED"));

        android.widget.Toast.makeText(activity, "Đã đăng xuất", android.widget.Toast.LENGTH_SHORT).show();
        refreshHeader();
    }

}
