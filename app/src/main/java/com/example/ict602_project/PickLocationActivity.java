package com.example.ict602_project;

import android.content.Intent;
import android.graphics.Color;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.Circle;
import com.google.android.gms.maps.model.CircleOptions;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;

public class PickLocationActivity extends AppCompatActivity implements OnMapReadyCallback {

    // Keys for sending the location back and forth
    public static final String EXTRA_LAT = "lat";
    public static final String EXTRA_LNG = "lng";
    public static final String EXTRA_RADIUS = "radius";

    private GoogleMap mMap;
    private Marker marker;
    private Circle circle;

    private LatLng selected;
    private int radius;

    EditText etSearch;
    Button btnSearch, btnUseLocation;
    ImageButton btnBack;
    TextView tvCoords;

    // Ask for location so the map can show the "my location" button
    ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> enableMyLocation());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_pick_location);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Starting position sent from Create Event (default: UiTM Shah Alam)
        double lat = getIntent().getDoubleExtra(EXTRA_LAT, 3.0698);
        double lng = getIntent().getDoubleExtra(EXTRA_LNG, 101.5005);
        radius = getIntent().getIntExtra(EXTRA_RADIUS, 100);
        selected = new LatLng(lat, lng);

        etSearch = findViewById(R.id.etSearch);
        btnSearch = findViewById(R.id.btnSearch);
        btnUseLocation = findViewById(R.id.btnUseLocation);
        btnBack = findViewById(R.id.btnBack);
        tvCoords = findViewById(R.id.tvCoords);

        // Load the map (as in Lab 8)
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        mapFragment.getMapAsync(this);

        btnSearch.setOnClickListener(v -> onMapSearch());
        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                onMapSearch();
                return true;
            }
            return false;
        });

        btnBack.setOnClickListener(v -> finish());

        // Send the chosen location back to Create Event
        btnUseLocation.setOnClickListener(v -> {
            Intent result = new Intent();
            result.putExtra(EXTRA_LAT, selected.latitude);
            result.putExtra(EXTRA_LNG, selected.longitude);
            setResult(RESULT_OK, result);
            finish();
        });
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;
        mMap.getUiSettings().setZoomControlsEnabled(true);

        // Pin + check-in circle at the starting position
        moveSelection(selected, true);

        // Tap anywhere on the map to move the pin
        mMap.setOnMapClickListener(latLng -> moveSelection(latLng, false));

        enableMyLocation();
    }

    /** Blue dot + "my location" button (top-right), like a normal map. */
    @SuppressLint("MissingPermission")
    private void enableMyLocation() {
        if (mMap == null) return;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            mMap.setMyLocationEnabled(true);
            mMap.getUiSettings().setMyLocationButtonEnabled(true);
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    /** Moves the pin and the check-in circle to a new position. */
    private void moveSelection(LatLng latLng, boolean moveCamera) {
        selected = latLng;

        if (marker == null) {
            marker = mMap.addMarker(new MarkerOptions().position(latLng).title("Venue"));
        } else {
            marker.setPosition(latLng);
        }

        if (circle == null) {
            circle = mMap.addCircle(new CircleOptions()
                    .center(latLng)
                    .radius(radius)                         // metres
                    .strokeColor(Color.parseColor("#1D4ED8"))
                    .strokeWidth(4f)
                    .fillColor(Color.parseColor("#331D4ED8")));  // see-through blue
        } else {
            circle.setCenter(latLng);
        }

        tvCoords.setText(String.format(Locale.US, "%.5f, %.5f", latLng.latitude, latLng.longitude));

        if (moveCamera) {
            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 17));
        }
    }

    /** Search a place by name (Geocoder, as in Lab 8). */
    private void onMapSearch() {
        String location = etSearch.getText().toString().trim();
        if (location.isEmpty() || mMap == null) return;

        Geocoder geocoder = new Geocoder(this);
        try {
            List<Address> addressList = geocoder.getFromLocationName(location, 1);
            if (addressList != null && !addressList.isEmpty()) {
                Address address = addressList.get(0);
                LatLng latLng = new LatLng(address.getLatitude(), address.getLongitude());
                moveSelection(latLng, true);
            } else {
                Toast.makeText(this, "Location not found", Toast.LENGTH_SHORT).show();
            }
        } catch (IOException e) {
            Toast.makeText(this, "Search failed. Check your internet connection.", Toast.LENGTH_SHORT).show();
        }
    }
}