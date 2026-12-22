package com.example.ict602_project;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ict602_project.model.Event;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

public class VenueMapActivity extends AppCompatActivity implements OnMapReadyCallback {

    private GoogleMap mMap;
    private FusedLocationProviderClient client;
    private Location myLocation;

    MaterialCardView cardSelected;
    TextView tvSelTitle, tvSelMeta, tvSelDistance;
    Button btnDetails, btnDirections;
    BottomNavigationView bottomNav;

    List<Event> upcoming = new ArrayList<>();
    Event selected;

    ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> enableMyLocation());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_venue_map);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        cardSelected = findViewById(R.id.cardSelected);
        tvSelTitle = findViewById(R.id.tvSelTitle);
        tvSelMeta = findViewById(R.id.tvSelMeta);
        tvSelDistance = findViewById(R.id.tvSelDistance);
        btnDetails = findViewById(R.id.btnDetails);
        btnDirections = findViewById(R.id.btnDirections);
        bottomNav = findViewById(R.id.bottomNav);

        NavHelper.setup(this, bottomNav, R.id.nav_map);

        client = LocationServices.getFusedLocationProviderClient(this);

        // Load the map (Lab 8)
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        mapFragment.getMapAsync(this);

        btnDetails.setOnClickListener(v -> {
            if (selected == null) return;
            Intent intent = new Intent(this, EventDetailActivity.class);
            intent.putExtra(Constants.EXTRA_EVENT_ID, selected.getEventId());
            startActivity(intent);
        });

        btnDirections.setOnClickListener(v -> {
            if (selected == null) return;
            Intent intent = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("google.navigation:q=" + selected.getLat() + "," + selected.getLng()));
            intent.setPackage("com.google.android.apps.maps");
            try {
                startActivity(intent);
            } catch (Exception e) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                        "https://www.google.com/maps/dir/?api=1&destination="
                                + selected.getLat() + "," + selected.getLng())));
            }
        });
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        mMap.getUiSettings().setZoomControlsEnabled(true);

        // Tap a pin -> show its card; tap the map -> hide it
        mMap.setOnMarkerClickListener(marker -> {
            selected = (Event) marker.getTag();
            showSelected();
            return false;   // also shows the pin's title and centres it
        });
        mMap.setOnMapClickListener(latLng -> cardSelected.setVisibility(View.GONE));

        enableMyLocation();
        loadEvents();
    }

    /** Blue "my location" dot + remember where I am (Lab 8). */
    @SuppressLint("MissingPermission")
    private void enableMyLocation() {
        boolean granted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (!granted) {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
            return;
        }
        if (mMap != null) mMap.setMyLocationEnabled(true);
        client.getLastLocation().addOnSuccessListener(location -> {
            myLocation = location;
            if (selected != null) showSelected();
        });
    }

    /** Every upcoming event gets a pin. */
    private void loadEvents() {
        FirebaseDatabase.getInstance().getReference(Constants.DB_EVENTS)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        long now = System.currentTimeMillis();
                        upcoming.clear();
                        mMap.clear();

                        LatLngBounds.Builder bounds = new LatLngBounds.Builder();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            Event e = child.getValue(Event.class);
                            if (e == null || e.getEndMillis() < now) continue;
                            upcoming.add(e);

                            LatLng pos = new LatLng(e.getLat(), e.getLng());
                            Marker marker = mMap.addMarker(new MarkerOptions()
                                    .position(pos)
                                    .title(e.getTitle())
                                    .snippet(e.getVenueName())
                                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)));
                            if (marker != null) marker.setTag(e);
                            bounds.include(pos);
                        }

                        if (upcoming.isEmpty()) {
                            // Default view: UiTM Shah Alam
                            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(3.0698, 101.5005), 15));
                        } else if (upcoming.size() == 1) {
                            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(
                                    new LatLng(upcoming.get(0).getLat(), upcoming.get(0).getLng()), 16));
                        } else {
                            // Zoom so every pin fits on screen
                            mMap.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 150));
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) { }
                });
    }

    private void showSelected() {
        if (selected == null) return;
        tvSelTitle.setText(selected.getTitle());
        tvSelMeta.setText(selected.getVenueName() + " · " + selected.getDate() + " · " + selected.getStartTime());

        if (myLocation != null) {
            float[] result = new float[1];
            Location.distanceBetween(myLocation.getLatitude(), myLocation.getLongitude(),
                    selected.getLat(), selected.getLng(), result);
            int metres = Math.round(result[0]);
            tvSelDistance.setText(metres >= 1000
                    ? String.format(java.util.Locale.US, "%.1f km away", metres / 1000f)
                    : metres + " m away");
            tvSelDistance.setVisibility(View.VISIBLE);
        } else {
            tvSelDistance.setVisibility(View.GONE);
        }
        cardSelected.setVisibility(View.VISIBLE);
    }
}