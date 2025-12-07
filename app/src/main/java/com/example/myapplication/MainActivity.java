package com.example.myapplication;


import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.navigation.NavigationView;



public class MainActivity extends AppCompatActivity {
    DrawerLayout drawer;
    NavigationView nav;
    ImageView ivMenu;
    nav_header headerCtrl;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.content_container, new MContent())
                    .commit();
        }

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        NavHelper.setup(bottomNav, this, R.id.nav_home);

        drawer = findViewById(R.id.drawerLayout);
        nav    = findViewById(R.id.navigationView);
        ivMenu = findViewById(R.id.toolbar);
        ivMenu.setOnClickListener(v -> drawer.openDrawer(GravityCompat.START));
        headerCtrl = new nav_header(this, nav);

        // Set rộng 70%
        int w = getResources().getDisplayMetrics().widthPixels;
        ViewGroup.LayoutParams lp = nav.getLayoutParams();
        lp.width = (int) (w * 0.7f);
        nav.setLayoutParams(lp);


        View header = nav.getHeaderView(0);
        MaterialCardView card = header.findViewById(R.id.cardAccount);
        card.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, user.class));
            drawer.closeDrawer(GravityCompat.START);
        });


    }

    @Override protected void onResume() {
        super.onResume();
        if (headerCtrl != null) headerCtrl.refreshHeader();
    }
}