package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomnavigation.BottomNavigationView;

public class bottom_nav extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);


        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.nav_home)      { return true; }
            if (item.getItemId() == R.id.nav_profile)   { startActivity(new Intent(this, user.class)); return true; }
            if (item.getItemId() == R.id.nav_bookings)  { startActivity(new Intent(this, user.class)); return true; }
            if (item.getItemId() == R.id.nav_settings)  { startActivity(new Intent(this, user.class)); return true; }
            return false;
        });

    }


}