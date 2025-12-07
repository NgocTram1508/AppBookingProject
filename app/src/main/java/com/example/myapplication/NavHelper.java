package com.example.myapplication;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.IdRes;

import com.google.android.material.bottomnavigation.BottomNavigationView;

public final class NavHelper {
    private NavHelper() {}

    public static void setup(BottomNavigationView nav, Activity activity, @IdRes int selectedId) {
        nav.setSelectedItemId(selectedId);
        nav.setOnItemReselectedListener(item -> {}); // bấm lại không làm gì

        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == selectedId) return true; // đã ở màn này rồi

            Intent i = null;
            Context c = activity;

            if (id == R.id.nav_home) {
                i = new Intent(c, MainActivity.class);
            } else if (id == R.id.nav_profile) {
                i = new Intent(c, user.class);
            } else if (id == R.id.nav_bookings) {
                i = new Intent(c, booking.class);
            } else if (id == R.id.nav_settings) {
                i = new Intent(c, setting.class);
            }

            if (i != null) {
                // tránh tạo chồng Activity, chuyển mượt
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                c.startActivity(i);
                activity.overridePendingTransition(0, 0);
                return true;
            }
            return false;
        });
    }
}
