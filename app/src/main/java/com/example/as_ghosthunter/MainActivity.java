package com.example.as_ghosthunter;

import android.Manifest;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Looper;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.FragmentManager;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.tasks.OnSuccessListener;

public class MainActivity extends AppCompatActivity implements MapFragment.MapListener, StatsFragment.StatsListener {

    private FusedLocationProviderClient fusedLocationClient;
    private Location currentLocation;
    private StatsFragment statsFragment;
    private MapFragment mapFragment;
    private LocationCallback locationCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        FragmentManager fragmentManager = getSupportFragmentManager();
        statsFragment = (StatsFragment) fragmentManager.findFragmentById(R.id.stats_fragment);
        mapFragment = (MapFragment) fragmentManager.findFragmentById(R.id.map_fragment);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.CAMERA}, 100);
        } else {
            getLastKnownLocation();
            startLocationUpdates();
        }
    }

    private void getLastKnownLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        fusedLocationClient.getLastLocation().addOnSuccessListener(this, new OnSuccessListener<Location>() {
            @Override
            public void onSuccess(Location location) {
                if (location != null) {
                    currentLocation = location;
                    updateStats();
                }
            }
        });
    }

    private void startLocationUpdates() {
        LocationRequest locationRequest = LocationRequest.create()
                .setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY)
                .setInterval(2000)
                .setFastestInterval(1000);

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {
                if (locationResult == null) return;
                currentLocation = locationResult.getLastLocation();
                updateStats();
            }
        };

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
        }
    }

    private void updateStats() {
        if (currentLocation == null || mapFragment == null || statsFragment == null) return;

        double minDistance = Double.MAX_VALUE;
        boolean nearAny = false;

        for (int i = 0; i < mapFragment.getHotspots().size(); i++) {
            if (!mapFragment.isCaptured(i)) {
                Location hotspotLoc = new Location("");
                hotspotLoc.setLatitude(mapFragment.getHotspots().get(i).latitude);
                hotspotLoc.setLongitude(mapFragment.getHotspots().get(i).longitude);
                float distance = currentLocation.distanceTo(hotspotLoc);
                if (distance < minDistance) {
                    minDistance = distance;
                }
                if (distance < 50) {
                    nearAny = true;
                }
            }
        }

        statsFragment.updateCapturedCount(mapFragment.getCapturedCount());
        if (minDistance != Double.MAX_VALUE) {
            statsFragment.updateDistance(minDistance);
        } else {
            statsFragment.updateDistance(-1);
        }
        statsFragment.showAlert(nearAny);
    }

    @Override
    public void onMarkerClick(int index, float distance) {
        if (mapFragment.isCaptured(index)) {
            Toast.makeText(this, "Ya capturado", Toast.LENGTH_SHORT).show();
            return;
        }

        if (currentLocation == null) {
            Toast.makeText(this, "Esperando ubicación...", Toast.LENGTH_SHORT).show();
            getLastKnownLocation();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Fantasma Detectado");
        builder.setMessage("Distancia: " + String.format("%.1f", distance) + " m");

        if (distance < 50) {
            builder.setPositiveButton("Capturar", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    Intent intent = new Intent(MainActivity.this, CaptureActivity.class);
                    intent.putExtra("marker_index", index);
                    startActivityForResult(intent, 1);
                }
            });
        } else {
            builder.setMessage("Fuera de rango\nDistancia: " + String.format("%.1f", distance) + " m\n(Necesitas estar a menos de 50m)");
        }

        builder.setNegativeButton("Salir", null);
        builder.show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1 && resultCode == RESULT_OK && data != null) {
            int index = data.getIntExtra("marker_index", -1);
            if (index != -1) {
                mapFragment.markAsCaptured(index);
                updateStats();

                MediaPlayer completado = MediaPlayer.create(this, R.raw.completado);
                completado.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                    @Override
                    public void onCompletion(MediaPlayer mp) {
                        mp.release();
                    }
                });
                completado.start();

                if (mapFragment.getCapturedCount() == 5) {
                    Toast.makeText(this, "¡Felicidades! Has capturado todos los fantasmas", Toast.LENGTH_LONG).show();
                }
            }
        }
    }

    @Override
    public void onAccelChanged(float x, float y, float z) {
        if (statsFragment != null) {
            statsFragment.updateAccel(x, y, z);
        }
    }

    public Location getCurrentLocation() {
        return currentLocation;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            getLastKnownLocation();
        }
        updateStats();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 100) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                getLastKnownLocation();
                startLocationUpdates();
            } else {
                Toast.makeText(this, "Permisos de ubicación necesarios", Toast.LENGTH_LONG).show();
            }
        }
    }
}