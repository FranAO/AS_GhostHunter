package com.example.as_ghosthunter;

import android.content.Context;
import android.location.Location;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MapFragment extends SupportMapFragment implements OnMapReadyCallback, GoogleMap.OnMarkerClickListener {

    private GoogleMap mMap;
    private List<LatLng> hotspots;
    private List<Marker> markers = new ArrayList<>();
    private boolean[] captured = new boolean[5];
    private int capturedCount = 0;
    private MapListener listener;

    public interface MapListener {
        void onMarkerClick(int index, float distance);
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof MapListener) {
            listener = (MapListener) context;
        }
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getMapAsync(this);

        hotspots = Arrays.asList(
                new LatLng(-17.772529, -63.154293),
                new LatLng(-17.773529, -63.155293),
                new LatLng(-17.771529, -63.153293),
                new LatLng(-17.774529, -63.156293),
                new LatLng(-17.770529, -63.152293)
        );
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        mMap.setOnMarkerClickListener(this);

        for (int i = 0; i < hotspots.size(); i++) {
            Marker marker = mMap.addMarker(new MarkerOptions()
                    .position(hotspots.get(i))
                    .title("Fantasma #" + (i + 1))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
            markers.add(marker);
        }

        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(hotspots.get(0), 15));
    }

    @Override
    public boolean onMarkerClick(@NonNull Marker marker) {
        int index = markers.indexOf(marker);
        if (index == -1) return false;

        float distance = 0;
        MainActivity activity = (MainActivity) getActivity();
        if (activity != null && activity.getCurrentLocation() != null) {
            Location hotspotLoc = new Location("");
            hotspotLoc.setLatitude(marker.getPosition().latitude);
            hotspotLoc.setLongitude(marker.getPosition().longitude);
            distance = activity.getCurrentLocation().distanceTo(hotspotLoc);
        }

        if (listener != null) {
            listener.onMarkerClick(index, distance);
        }
        return true;
    }

    public void markAsCaptured(int index) {
        if (index >= 0 && index < captured.length && !captured[index]) {
            captured[index] = true;
            capturedCount++;
            markers.get(index).setIcon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED));
            markers.get(index).setTitle("Fantasma #" + (index + 1) + " - Capturado");
        }
    }

    public List<LatLng> getHotspots() {
        return hotspots;
    }

    public boolean isCaptured(int index) {
        if (index >= 0 && index < captured.length) {
            return captured[index];
        }
        return false;
    }

    public int getCapturedCount() {
        return capturedCount;
    }
}