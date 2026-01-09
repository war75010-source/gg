package com.example.gg2;

// This file was intentionally neutralized because the project uses Kotlin `com.example.gg.MainActivity`.
// Original Java MainActivity created by the assistant removed to avoid duplicate class name conflicts.

//import android.os.Bundle;
//import android.view.MenuItem;
//import android.view.View;
//import android.widget.TextView;
//
//import androidx.annotation.NonNull;
//import androidx.appcompat.app.ActionBarDrawerToggle;
//import androidx.appcompat.app.AppCompatActivity;
//import androidx.appcompat.widget.Toolbar;
//import androidx.core.view.GravityCompat;
//import androidx.drawerlayout.widget.DrawerLayout;
//import androidx.recyclerview.widget.LinearLayoutManager;
//import androidx.recyclerview.widget.RecyclerView;
//
//import com.google.android.material.navigation.NavigationView;
//
//import java.util.ArrayList;
//import java.util.List;
//
//public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {
//
//    private DrawerLayout drawerLayout;
//    private NavigationView navigationView;
//    private RecyclerView rvContacts;
//    private TextView navHeaderName;
//
//    @Override
//    protected void onCreate(Bundle savedInstanceState) {
//        super.onCreate(savedInstanceState);
//        setContentView(R.layout.activity_main);
//
//        Toolbar toolbar = findViewById(R.id.toolbar);
//        setSupportActionBar(toolbar);
//
//        drawerLayout = findViewById(R.id.drawer_layout);
//        navigationView = findViewById(R.id.nav_view);
//        navigationView.setNavigationItemSelectedListener(this);
//
//        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(this, drawerLayout, toolbar,
//                R.string.navigation_drawer_open, R.string.navigation_drawer_close);
//        drawerLayout.addDrawerListener(toggle);
//        toggle.syncState();
//
//        View header = navigationView.getHeaderView(0);
//        navHeaderName = header.findViewById(R.id.nav_header_name);
//
//        // TODO: set registered user name from registration flow. For now a placeholder
//        navHeaderName.setText("User Name");
//
//        rvContacts = findViewById(R.id.rvContacts);
//        rvContacts.setLayoutManager(new LinearLayoutManager(this));
//        ContactsAdapter adapter = new ContactsAdapter(mockContacts());
//        rvContacts.setAdapter(adapter);
//
//        TextView tvEmpty = findViewById(R.id.tvEmptyContacts);
//        tvEmpty.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
//
//        // SearchView wiring left to user implementation; currently visual only
//    }
//
//    private List<String> mockContacts() {
//        List<String> list = new ArrayList<>();
//        // mock a few names
//        list.add("Alice");
//        list.add("Bob");
//        list.add("Charlie");
//        return list;
//    }
//
//    @Override
//    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
//        int id = item.getItemId();
//        if (id == R.id.nav_contacts) {
//            drawerLayout.closeDrawer(GravityCompat.START);
//            return true;
//        }
//        return false;
//    }
//
//    @Override
//    public void onBackPressed() {
//        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
//            drawerLayout.closeDrawer(GravityCompat.START);
//        } else {
//            super.onBackPressed();
//        }
//    }
//}
