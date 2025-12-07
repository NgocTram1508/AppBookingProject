package com.example.myapplication;

import android.app.DatePickerDialog;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class payment extends AppCompatActivity {

    private static final String BASE         = "http://10.0.2.2:8080/bookingPHP/";
    private static final String API_BILL_ADD = BASE + "bills_add.php";

    private TextView txtRoomName, txtRoomLocation, txtCustomerName,
            txtNgayDat, txtNgayTra, txtTotalPrice;
    private Button btnPay, btnCancel;

    private int customerId, homeId;
    private String customerName = "", homestayName = "", homestayLocation = "";
    private long pricePerNight = 0L;

    private Calendar checkInCal, checkOutCal;
    private final SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payment);

        txtRoomName      = findViewById(R.id.txtRoomName);
        txtRoomLocation  = findViewById(R.id.txtRoomLocation);
        txtCustomerName  = findViewById(R.id.txtCustomerName);
        txtNgayDat       = findViewById(R.id.txtNgayDat);
        txtNgayTra       = findViewById(R.id.txtNgayTra);
        txtTotalPrice    = findViewById(R.id.txtTotalPrice);
        btnPay           = findViewById(R.id.btnPay);
        btnCancel        = findViewById(R.id.btnCancel);

        // Nhận dữ liệu từ room_detail
        homeId           = getIntent().getIntExtra("home_id", -1);
        pricePerNight    = getIntent().getLongExtra("price", 0L);
        homestayName     = getIntent().getStringExtra("homestay_name");
        homestayLocation = getIntent().getStringExtra("homestay_location");

        // Đăng nhập
        customerId   = getSharedPreferences("auth", MODE_PRIVATE).getInt("auth_customer_id", -1);
        customerName = getSharedPreferences("auth", MODE_PRIVATE).getString("auth_customer_name", "");

        txtRoomName.setText(TextUtils.isEmpty(homestayName) ? "-" : homestayName);
        txtRoomLocation.setText(TextUtils.isEmpty(homestayLocation) ? "-" : homestayLocation);
        txtCustomerName.setText(TextUtils.isEmpty(customerName) ? "-" : customerName);
        updateTotal();

//        // Chưa đăng nhập thì không cho thanh toán
//        btnPay.setEnabled(customerId > 0);
//        if (customerId <= 0) {
//            Toast.makeText(this, "Bạn cần đăng nhập để đặt phòng", Toast.LENGTH_SHORT).show();
//        }

        // Chọn ngày
        txtNgayDat.setOnClickListener(v -> pickCheckIn());
        txtNgayTra.setOnClickListener(v -> pickCheckOut());

        btnPay.setOnClickListener(v -> submitBill());
        btnCancel.setOnClickListener(v -> finish());
    }

    private void pickCheckIn() {
        Calendar today = Calendar.getInstance();
        DatePickerDialog d = new DatePickerDialog(this, (v, y, m, d1) -> {
            checkInCal = Calendar.getInstance();
            checkInCal.set(y, m, d1, 0, 0, 0);
            txtNgayDat.setText(df.format(checkInCal.getTime()));
            if (checkOutCal != null && !checkOutCal.after(checkInCal)) {
                checkOutCal = null; txtNgayTra.setText("");
            }
            updateTotal();
        }, today.get(Calendar.YEAR), today.get(Calendar.MONTH), today.get(Calendar.DAY_OF_MONTH));
        d.getDatePicker().setMinDate(today.getTimeInMillis());
        d.show();
    }

    private void pickCheckOut() {
        if (checkInCal == null) {
            Toast.makeText(this, "Chọn ngày đặt phòng trước", Toast.LENGTH_SHORT).show();
            return;
        }
        Calendar min = (Calendar) checkInCal.clone();
        min.add(Calendar.DAY_OF_MONTH, 1);
        DatePickerDialog d = new DatePickerDialog(this, (v, y, m, d1) -> {
            checkOutCal = Calendar.getInstance();
            checkOutCal.set(y, m, d1, 0, 0, 0);
            txtNgayTra.setText(df.format(checkOutCal.getTime()));
            updateTotal();
        }, min.get(Calendar.YEAR), min.get(Calendar.MONTH), min.get(Calendar.DAY_OF_MONTH));
        d.getDatePicker().setMinDate(min.getTimeInMillis());
        d.show();
    }

    private long nights() {
        if (checkInCal == null || checkOutCal == null) return 0;
        long ms = checkOutCal.getTimeInMillis() - checkInCal.getTimeInMillis();
        return ms / (1000L * 60 * 60 * 24);
    }

    private void updateTotal() {
        long n = nights();
        long total = pricePerNight * n;
        NumberFormat nf = NumberFormat.getInstance(new Locale("vi","VN"));
        txtTotalPrice.setText(n > 0 ? nf.format(total) + " VNĐ" : "—");
    }

    private void submitBill() {
        if (customerId <= 0) { Toast.makeText(this,"Bạn cần đăng nhập",Toast.LENGTH_SHORT).show(); return; }
        if (homeId <= 0 || pricePerNight <= 0) { Toast.makeText(this,"Thiếu dữ liệu phòng",Toast.LENGTH_SHORT).show(); return; }
        if (checkInCal == null || checkOutCal == null) { Toast.makeText(this,"Chọn ngày nhận/trả",Toast.LENGTH_SHORT).show(); return; }
        long n = nights();
        if (n <= 0) { Toast.makeText(this,"Ngày trả phải sau ngày nhận",Toast.LENGTH_SHORT).show(); return; }

        final String ci = df.format(checkInCal.getTime());
        final String co = df.format(checkOutCal.getTime());
        final long total = pricePerNight * n;

        new AsyncTask<Void,Void,String>(){
            Exception err; android.app.ProgressDialog pd;
            @Override protected void onPreExecute() {
                pd = new android.app.ProgressDialog(payment.this);
                pd.setMessage("Đang tạo hóa đơn..."); pd.setCancelable(false); pd.show();
            }
            @Override protected String doInBackground(Void... vv) {
                try {
                    String body = "customer_id="+ URLEncoder.encode(String.valueOf(customerId),"UTF-8") +
                            "&home_id="+ URLEncoder.encode(String.valueOf(homeId),"UTF-8") +
                            "&check_in_date="+ URLEncoder.encode(ci,"UTF-8") +
                            "&check_out_date="+ URLEncoder.encode(co,"UTF-8") +
                            "&total_price="+ URLEncoder.encode(String.valueOf(total),"UTF-8");
                    HttpURLConnection c = (HttpURLConnection) new URL(API_BILL_ADD).openConnection();
                    c.setRequestMethod("POST"); c.setDoOutput(true);
                    c.setConnectTimeout(10000); c.setReadTimeout(10000);
                    c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
                    OutputStream os = c.getOutputStream(); os.write(body.getBytes("UTF-8")); os.flush(); os.close();
                    int code = c.getResponseCode();
                    BufferedReader br = new BufferedReader(new InputStreamReader(
                            (code>=200&&code<300)? c.getInputStream() : c.getErrorStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder(); String line;
                    while((line=br.readLine())!=null) sb.append(line); br.close();
                    return sb.toString();
                } catch (Exception e) { err = e; return null; }
            }
            @Override protected void onPostExecute(String resp) {
                if (pd!=null && pd.isShowing()) pd.dismiss();
                if (err!=null || resp==null) { Toast.makeText(payment.this,"Lỗi: "+(err!=null?err.getMessage():"unknown"),Toast.LENGTH_LONG).show(); return; }
                try {
                    org.json.JSONObject o = new org.json.JSONObject(resp);
                    if (o.optBoolean("ok", false)) {
                        Toast.makeText(payment.this,"Đặt phòng thành công!",Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(payment.this,"Không tạo được: "+o.optString("error",""),Toast.LENGTH_LONG).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(payment.this,"Phản hồi không hợp lệ: "+resp,Toast.LENGTH_LONG).show();
                }
            }
        }.execute();
    }
}
