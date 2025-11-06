package com.example.as_ghosthunter;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

public class StatsFragment extends Fragment implements SensorEventListener {

    private TextView tvCapturedCount, tvDistance, tvAlert, tvAccelX, tvAccelY, tvAccelZ;
    private SensorManager sensorManager;
    private Sensor accelerometer;
    private StatsListener listener;

    public interface StatsListener {
        void onAccelChanged(float x, float y, float z);
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        if (context instanceof StatsListener) {
            listener = (StatsListener) context;
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_stats, container, false);

        tvCapturedCount = view.findViewById(R.id.tv_captured_count);
        tvDistance = view.findViewById(R.id.tv_distance);
        tvAlert = view.findViewById(R.id.tv_alert);
        tvAccelX = view.findViewById(R.id.tv_accel_x);
        tvAccelY = view.findViewById(R.id.tv_accel_y);
        tvAccelZ = view.findViewById(R.id.tv_accel_z);

        sensorManager = (SensorManager) getActivity().getSystemService(Context.SENSOR_SERVICE);
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);

        if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL);
        } else {
            Toast.makeText(getContext(), "Acelerómetro no disponible", Toast.LENGTH_LONG).show();
        }

        return view;
    }

    public void updateCapturedCount(int count) {
        if (tvCapturedCount != null) {
            tvCapturedCount.setText("Fantasmas Capturados: " + count + "/5");
        }
    }

    public void updateDistance(double distance) {
        if (tvDistance != null) {
            if (distance == -1) {
                tvDistance.setText("¡Todos capturados!");
            } else {
                tvDistance.setText("Distancia al más cercano: " + String.format("%.1f m", distance));
            }
        }
    }

    public void showAlert(boolean show) {
        if (tvAlert != null) {
            tvAlert.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    public void updateAccel(float x, float y, float z) {
        if (tvAccelX != null) tvAccelX.setText(String.format("%.2f", x));
        if (tvAccelY != null) tvAccelY.setText(String.format("%.2f", y));
        if (tvAccelZ != null) tvAccelZ.setText(String.format("%.2f", z));
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            float x = event.values[0];
            float y = event.values[1];
            float z = event.values[2];

            if (listener != null) {
                listener.onAccelChanged(x, y, z);
            }
            updateAccel(x, y, z);
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    @Override
    public void onResume() {
        super.onResume();
        if (accelerometer != null && sensorManager != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }
}