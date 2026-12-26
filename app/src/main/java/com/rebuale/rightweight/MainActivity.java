package com.rebuale.rightweight;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private PoseDetector detector;
    private PoseView poseView;

    private final ActivityResultLauncher<String> permission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok -> {
                if (ok) startCamera();
                else Toast.makeText(this, "Serve il permesso fotocamera", Toast.LENGTH_LONG).show();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        poseView = findViewById(R.id.poseView);
        try {
            detector = new PoseDetector(this, "yolo26n-pose.onnx");
        } catch (Exception e) {
            Log.e("Pose", "Modello non caricato", e);
            Toast.makeText(this, "Modello non caricato: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) startCamera();
        else permission.launch(Manifest.permission.CAMERA);
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();
                analysis.setAnalyzer(executor, this::analyze);
                // Per la fotocamera frontale: DEFAULT_FRONT_CAMERA
                future.get().bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, analysis);
            } catch (Exception e) {
                Log.e("Pose", "Errore fotocamera", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void analyze(ImageProxy image) {
        try {
            Matrix rotation = new Matrix();
            rotation.postRotate(image.getImageInfo().getRotationDegrees());
            Bitmap raw = image.toBitmap();
            Bitmap frame = Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), rotation, true);
            List<PoseDetector.Person> people = detector.detect(frame);
            runOnUiThread(() -> poseView.show(frame, people));
        } catch (Exception e) {
            Log.e("Pose", "Errore inferenza", e);
        } finally {
            image.close();
        }
    }

    @Override
    protected void onDestroy() {
        // chiude il modello sullo stesso thread che lo usa
        executor.execute(() -> { if (detector != null) detector.close(); });
        executor.shutdown();
        super.onDestroy();
    }
}