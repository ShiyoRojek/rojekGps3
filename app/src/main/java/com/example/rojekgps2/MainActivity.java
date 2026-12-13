package com.example.rojekgps2;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.MediaScannerConnection;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.preference.PreferenceManager;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.navigationrail.NavigationRailView;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends AppCompatActivity implements LocationListener {

    SwipeRefreshLayout swipeRefreshLayout;

    private final String[] permissions = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
    };

    private TextView bestprovider;
    private TextView longitude;
    private TextView latitude;
    private TextView archivaldata;
    private TextView text_network;
    private TextView text_gps;
    private MapView map;
    private MapController mapController;

    private Criteria criteria;
    private LocationManager locationManager;
    private String bp;
    private Location location;

    private double latitudeD;
    private double longitudeD;

    private Marker marker;
    private NavigationRailView navigationRail;




    private final ActivityResultLauncher<String[]> requestMultiplePermissionsLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        if (Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_FINE_LOCATION))
                                || Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_COARSE_LOCATION))) {
                            startLocation();
                        }
                    });

    private final ActivityResultLauncher<String> storagePermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (granted) {
                            saveMap();
                        }
                    });

    @SuppressLint({"WrongViewCast", "MissingInflatedId"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Context context = getApplicationContext();
        Configuration.getInstance().load(
                context,
                PreferenceManager.getDefaultSharedPreferences(context)
        );
        Configuration.getInstance().setUserAgentValue(getPackageName());

        setContentView(R.layout.activity_main);

        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout);
        text_network = findViewById(R.id.text_network);
        text_gps = findViewById(R.id.text_gps);

        bestprovider = findViewById(R.id.bestprovider);
        longitude = findViewById(R.id.longitude);
        latitude = findViewById(R.id.latitude);
        archivaldata = findViewById(R.id.archivaldata);

        criteria = new Criteria();
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        swipeRefreshLayout.setOnRefreshListener(() -> {
            checkStatus();
            startLocation();
            map.invalidate();
            swipeRefreshLayout.setRefreshing(false);
        });

        swipeRefreshLayout.setColorSchemeColors(Color.YELLOW);

        map = findViewById(R.id.map);

        XYTileSource cyclOSM = new XYTileSource(
                "CyclOSM",
                0, 20, 256, ".png",
                new String[]{
                        "https://a.tile-cyclosm.openstreetmap.fr/cyclosm/",
                        "https://b.tile-cyclosm.openstreetmap.fr/cyclosm/",
                        "https://c.tile-cyclosm.openstreetmap.fr/cyclosm/"
                },
                "© OpenStreetMap contributors, CyclOSM"
        );

        map.setTileSource(cyclOSM);
        map.setBuiltInZoomControls(true);
        map.setMultiTouchControls(true);

        mapController = (MapController) map.getController();
        mapController.setZoom(15.0);

        map.addMapListener(new MapListener() {
            @Override
            public boolean onScroll(ScrollEvent event) {
                Log.i("GPSA", "onScroll()");
                return false;
            }

            @Override
            public boolean onZoom(ZoomEvent event) {
                Log.i("GPSA", "onZoom()");
                return false;
            }
        });

        navigationRail = findViewById(R.id.navigationRail);

        navigationRail.setOnItemSelectedListener(item -> {

            int id = item.getItemId();

            if (id == R.id.nav_sms) {

                sendSms();

            } else if (id == R.id.nav_save) {

                saveMap();

            } else if (id == R.id.nav_share) {

                shareLocation();

            } else if (id == R.id.nav_weather) {

                openWeather();
                return false;
            }

            return true;
        });
        checkStatus();
        startLocation();
    }

    private void sendSms(){
        if (location == null) {
            Toast.makeText(this, "No location available",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        String coordinates = latitudeD + " " + longitudeD;

        Intent intent = new Intent(Intent.ACTION_SENDTO);
        intent.setData(Uri.parse("smsto:"));
        intent.putExtra("sms_body", coordinates);
        try {
            startActivity(intent);
        }catch (Exception e){
            Toast.makeText(this, "No SMS application", Toast.LENGTH_SHORT).show();

        }

    }

    private void saveMap() {

        if (Build.VERSION.SDK_INT <= 28 &&
                ActivityCompat.checkSelfPermission(this,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        != PackageManager.PERMISSION_GRANTED) {

            storagePermissionLauncher.launch(
                    Manifest.permission.WRITE_EXTERNAL_STORAGE);

            return;
        }

        if (map.getWidth() == 0 || map.getHeight() == 0) {
            return;
        }

        Bitmap bitmap = Bitmap.createBitmap(
                map.getWidth(),
                map.getHeight(),
                Bitmap.Config.ARGB_8888
        );

        Canvas canvas = new Canvas(bitmap);

        map.draw(canvas);

        String filename = "map_" + System.currentTimeMillis() + ".png";

        try {

            if (Build.VERSION.SDK_INT >= 29) {

                ContentValues values = new ContentValues();

                values.put(MediaStore.Images.Media.DISPLAY_NAME,
                        filename);

                values.put(MediaStore.Images.Media.MIME_TYPE,
                        "image/png");

                values.put(MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES);

                Uri uri = getContentResolver().insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        values
                );

                if (uri == null) {
                    throw new Exception("Cannot create image");
                }

                try (OutputStream stream =
                             getContentResolver().openOutputStream(uri)) {

                    if (stream == null ||
                            !bitmap.compress(Bitmap.CompressFormat.PNG,
                                    100, stream)) {

                        throw new Exception("Cannot save image");
                    }
                }

            } else {

                File directory = Environment
                        .getExternalStoragePublicDirectory(
                                Environment.DIRECTORY_PICTURES);

                directory.mkdirs();

                File file = new File(directory, filename);

                try (FileOutputStream stream = new FileOutputStream(file)) {

                    if (!bitmap.compress(Bitmap.CompressFormat.PNG,
                            100, stream)) {

                        throw new Exception("Cannot save image");
                    }
                }

                MediaScannerConnection.scanFile(
                        this,
                        new String[]{file.getAbsolutePath()},
                        new String[]{"image/png"},
                        null
                );
            }

            Toast.makeText(this, "Map saved!",
                    Toast.LENGTH_SHORT).show();

        } catch (Exception e) {

            Log.e("GPS", "Error saving map", e);

            Toast.makeText(this, "Error saving map",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void shareLocation(){
        if (location == null){
            Toast.makeText(this, "No location available", Toast.LENGTH_SHORT).show();
            return;
        }

        String coordinates = latitudeD + " " + longitudeD;

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, coordinates);

        startActivity(Intent.createChooser(intent, "Udostępnij wyniki"));
    }



    public void addMarkerToMap(GeoPoint center){
        if (marker == null){
            marker = new Marker(map);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setIcon(getDrawable(R.drawable.marker));
            marker.setTitle("My position");
            map.getOverlays().add(marker);
        }

        marker.setPosition(center);
        map.invalidate();
    }

    private void checkStatus() {

        if (isNetworkAvailable()) {
            text_network.setText("Internet: ON");
            text_network.setTextColor(Color.GREEN);
        } else {
            text_network.setText("Internet: OFF");
            text_network.setTextColor(Color.RED);
        }

        if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            text_gps.setText("GPS: ON");
            text_gps.setTextColor(Color.GREEN);
        } else {
            text_gps.setText("GPS: OFF");
            text_gps.setTextColor(Color.RED);
        }
    }

private void openWeather(){
        if (location == null){
            Toast.makeText(this, "No location available", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(this, MyWeather.class);
    intent.putExtra("latitude", latitudeD);
    intent.putExtra("longitude", longitudeD);

    startActivity(intent);
}

    private void startLocation() {

        boolean finePermission =
                ActivityCompat.checkSelfPermission(this,
                        Manifest.permission.ACCESS_FINE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED;

        boolean coarsePermission =
                ActivityCompat.checkSelfPermission(this,
                        Manifest.permission.ACCESS_COARSE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED;

        if (!finePermission && !coarsePermission) {

            requestMultiplePermissionsLauncher.launch(permissions);
            return;
        }

        checkStatus();

        if (finePermission && locationManager.isProviderEnabled(
                LocationManager.GPS_PROVIDER)) {

            bp = LocationManager.GPS_PROVIDER;

        } else if (locationManager.isProviderEnabled(
                LocationManager.NETWORK_PROVIDER)) {

            bp = LocationManager.NETWORK_PROVIDER;

        } else {

            bp = null;
        }

        bestprovider.setText("Best provider: " + bp);

        Log.i("AN", "Provider: " + bp);

        if (bp != null) {

            locationManager.removeUpdates(this);

            locationManager.requestLocationUpdates(
                    bp,
                    1000,
                    1,
                    this
            );

            location = locationManager.getLastKnownLocation(bp);

            if (location != null) {

                updateMap(location);

            } else {

                Toast.makeText(this,
                        "Waiting for location...",
                        Toast.LENGTH_SHORT).show();
            }

        } else {

            Toast.makeText(this,
                    "No suitable location provider",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager == null) {
            return false;
        }

        Network network = connectivityManager.getActiveNetwork();

        if (network == null){
            return false;
        }

        NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(network);
        return capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);

    }

    @Override
    public void onLocationChanged(@NonNull Location location) {
        this.location = location;
        updateMap(location);
        Toast.makeText(this, "Location updated", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onProviderEnabled(@NonNull String provider) {
        checkStatus();
    }

    @Override
    public void onProviderDisabled(@NonNull String provider) {
        checkStatus();
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (map != null) {
            map.onResume();
        }
        checkStatus();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (map != null) {
            map.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        if (locationManager != null) {
            locationManager.removeUpdates(this);
        }
        super.onDestroy();
    }

    private void updateMap(Location location) {
        latitudeD = location.getLatitude();
        longitudeD = location.getLongitude();

        latitude.setText(String.format("Latitude: %s", latitudeD));
        longitude.setText(String.format("Longitude: %s", longitudeD));
        archivaldata.setText(String.format("%s %s   :   %s\n", archivaldata.getText(), latitudeD, longitudeD));

        GeoPoint currentPoint = new GeoPoint(latitudeD, longitudeD);
        mapController.setCenter(currentPoint);
        mapController.animateTo(currentPoint);
        addMarkerToMap(currentPoint);
    }
}
