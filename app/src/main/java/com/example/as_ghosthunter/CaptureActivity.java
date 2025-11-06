package com.example.as_ghosthunter;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.Image;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.Random;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CaptureActivity extends AppCompatActivity implements SensorEventListener {
    private PreviewView previewView;
    private ImageView ghostOverlay;
    private ProgressBar hpBar;
    private TextView instructions;
    private MediaPlayer mediaPlayer;
    private int hp = 100;
    private int markerIndex;
    private boolean ghostDefeated = false;
    private boolean ghostFound = false;
    private SensorManager sensorManager;
    private Sensor gyroscope;
    private Sensor accelerometer;
    private float targetRotationY;
    private float targetRotationZ;
    private float currentRotationY = 0;
    private float currentRotationZ = 0;
    private static final float DETECTION_THRESHOLD = 30f;

    private com.google.mlkit.vision.text.TextRecognizer textRecognizer;
    private ExecutorService cameraExecutor;
    private FrameLayout captureFrame;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_capture);

        previewView = findViewById(R.id.preview_view);
        ghostOverlay = findViewById(R.id.ghost_overlay);
        hpBar = findViewById(R.id.hp_bar);
        instructions = findViewById(R.id.instructions);
        captureFrame = findViewById(R.id.capture_frame);

        markerIndex = getIntent().getIntExtra("marker_index", -1);

        instructions.setText("¡Busca al fantasma!\nMueve tu cámara");
        hpBar.setProgress(hp);
        ghostOverlay.setVisibility(View.INVISIBLE);

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        gyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);

        if (gyroscope != null) {
            sensorManager.registerListener(this, gyroscope, SensorManager.SENSOR_DELAY_GAME);
        }
        if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
        }

        Random random = new Random();
        targetRotationY = random.nextInt(360) - 180;
        targetRotationZ = random.nextInt(60) - 30;

        mediaPlayer = MediaPlayer.create(this, R.raw.captura);
        mediaPlayer.setLooping(true);
        mediaPlayer.start();

        cameraExecutor = Executors.newSingleThreadExecutor();
        textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, 101);
        }

        captureFrame.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN && !ghostDefeated && ghostFound) {
                    hp -= 20;
                    if (hp < 0) hp = 0;
                    hpBar.setProgress(hp);
                    if (hp <= 0) {
                        derrotarFantasma();
                    }
                }
                return true;
            }
        });
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();

                analysis.setAnalyzer(cameraExecutor, this::procesarFrameConMLKit);

                CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, analysis);

            } catch (ExecutionException | InterruptedException e) {
                Log.e("CaptureActivity", "Error starting camera", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @SuppressLint("UnsafeOptInUsageError")
    private void procesarFrameConMLKit(ImageProxy imageProxy) {
        if (!ghostFound || ghostDefeated) {
            imageProxy.close();
            return;
        }

        Image mediaImage = imageProxy.getImage();
        if (mediaImage == null) {
            imageProxy.close();
            return;
        }

        int rotationDegrees = imageProxy.getImageInfo().getRotationDegrees();
        InputImage image = InputImage.fromMediaImage(mediaImage, rotationDegrees);

        textRecognizer
                .process(image)
                .addOnSuccessListener(visionText -> {
                    String fullText = visionText.getText();
                    if (fullText != null) {
                        String normalized = fullText.toUpperCase();
                        if (normalized.contains("DERROTAR")) {
                            runOnUiThread(this::derrotarFantasma);
                        }
                    }
                })
                .addOnFailureListener(e -> Log.e("CaptureActivity", "ML Kit error", e))
                .addOnCompleteListener(task -> imageProxy.close());
    }

    private void derrotarFantasma() {
        if (ghostDefeated) return;
        ghostDefeated = true;
        hp = 0;
        hpBar.setProgress(hp);

        if (mediaPlayer != null) {
            if (mediaPlayer.isPlaying()) {
                mediaPlayer.stop();
            }
            mediaPlayer.release();
            mediaPlayer = null;
        }

        ghostOverlay.setImageResource(R.drawable.derrotado);
        ghostOverlay.setVisibility(View.VISIBLE);
        instructions.setText("¡Fantasma Capturado!");

        final MediaPlayer derrotado = MediaPlayer.create(CaptureActivity.this, R.raw.derrotado);
        derrotado.setOnCompletionListener(mp -> {
            mp.release();
            captureFrame.postDelayed(() -> {
                Intent result = new Intent();
                result.putExtra("marker_index", markerIndex);
                setResult(RESULT_OK, result);
                finish();
            }, 2000);
        });
        derrotado.start();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 101) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            } else {
                Toast.makeText(this, "Permiso de cámara necesario", Toast.LENGTH_SHORT).show();
                finish();
            }
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (ghostDefeated) return;

        if (event.sensor.getType() == Sensor.TYPE_GYROSCOPE) {
            float rotationRateY = event.values[1];
            float rotationRateZ = event.values[2];

            currentRotationY += Math.toDegrees(rotationRateY);
            currentRotationZ += Math.toDegrees(rotationRateZ);

            if (currentRotationY > 180) currentRotationY -= 360;
            if (currentRotationY < -180) currentRotationY += 360;
            if (currentRotationZ > 90) currentRotationZ -= 180;
            if (currentRotationZ < -90) currentRotationZ += 180;
        }

        if (!ghostFound) {
            float diffY = Math.abs(currentRotationY - targetRotationY);
            float diffZ = Math.abs(currentRotationZ - targetRotationZ);

            if (diffY > 180) diffY = 360 - diffY;

            if (diffY < DETECTION_THRESHOLD && diffZ < DETECTION_THRESHOLD) {
                ghostFound = true;
                ghostOverlay.setVisibility(View.VISIBLE);
                instructions.setText("¡Fantasma encontrado!\n¡Apreta varias veces o di DERROTAR!");
                hpBar.setVisibility(View.VISIBLE);
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mediaPlayer != null) {
            if (mediaPlayer.isPlaying()) {
                mediaPlayer.stop();
            }
            mediaPlayer.release();
            mediaPlayer = null;
        }
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        if (cameraExecutor != null && !cameraExecutor.isShutdown()) {
            cameraExecutor.shutdown();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
        }
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mediaPlayer != null && !ghostDefeated) {
            mediaPlayer.start();
        }
        if (sensorManager != null) {
            if (gyroscope != null) {
                sensorManager.registerListener(this, gyroscope, SensorManager.SENSOR_DELAY_GAME);
            }
            if (accelerometer != null) {
                sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
            }
        }
    }
}
