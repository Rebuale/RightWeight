package com.rebuale.rightweight;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.TextView;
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
    private static final String KEY_FRONT = "front_camera";
    private static final String KEY_POINT_NUMBERS = "point_numbers";
    private static final String KEY_LIMB_LABELS = "limb_labels";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private PoseDetector detector;
    private PoseView poseView;
    private ImageView switchButton;
    private ProcessCameraProvider cameraProvider;
    private boolean useFront = false;

    private final SquatCounter squatCounter = new SquatCounter();
    private TextView tvSquatCount;
    private TextView tvSquatState;

    private final PushUpCounter pushUpCounter = new PushUpCounter();
    private TextView tvPushUpCount;
    private TextView tvPushUpState;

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
        switchButton = findViewById(R.id.switchCamera);

        tvSquatCount = findViewById(R.id.tvSquatCount);
        tvSquatState = findViewById(R.id.tvSquatState);
        View btnResetSquat = findViewById(R.id.btnResetSquat);

        tvPushUpCount = findViewById(R.id.tvPushUpCount);
        tvPushUpState = findViewById(R.id.tvPushUpState);
        View btnResetPushUp = findViewById(R.id.btnResetPushUp);

        CompoundButton switchPointNumbers = findViewById(R.id.switchPointNumbers);
        CompoundButton switchLimbLabels = findViewById(R.id.switchLimbLabels);

        if (savedInstanceState != null) {
            useFront = savedInstanceState.getBoolean(KEY_FRONT);
            if (switchPointNumbers != null) {
                switchPointNumbers.setChecked(savedInstanceState.getBoolean(KEY_POINT_NUMBERS, true));
            }
            if (switchLimbLabels != null) {
                switchLimbLabels.setChecked(savedInstanceState.getBoolean(KEY_LIMB_LABELS, true));
            }
        }

        if (switchPointNumbers != null) {
            poseView.setShowPointNumber(switchPointNumbers.isChecked());
            switchPointNumbers.setOnCheckedChangeListener((v, isChecked) -> poseView.setShowPointNumber(isChecked));
        }

        if (switchLimbLabels != null) {
            poseView.setShowLimbLabel(switchLimbLabels.isChecked());
            switchLimbLabels.setOnCheckedChangeListener((v, isChecked) -> poseView.setShowLimbLabel(isChecked));
        }

        if (btnResetSquat != null) {
            btnResetSquat.setOnClickListener(v -> {
                squatCounter.reset();
                updateSquatUI();
            });
        }

        if (btnResetPushUp != null) {
            btnResetPushUp.setOnClickListener(v -> {
                pushUpCounter.reset();
                updatePushUpUI();
            });
        }

        if (switchButton != null) {
            switchButton.setOnClickListener(v -> {
                useFront = !useFront;
                bindCamera();
            });
        }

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

    @Override
    protected void onSaveInstanceState(@androidx.annotation.NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_FRONT, useFront);
        CompoundButton switchPointNumbers = findViewById(R.id.switchPointNumbers);
        CompoundButton switchLimbLabels = findViewById(R.id.switchLimbLabels);
        if (switchPointNumbers != null) outState.putBoolean(KEY_POINT_NUMBERS, switchPointNumbers.isChecked());
        if (switchLimbLabels != null) outState.putBoolean(KEY_LIMB_LABELS, switchLimbLabels.isChecked());
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                cameraProvider = future.get();
                bindCamera();
                // il pulsante si attiva solo se ci sono entrambe le fotocamere
                switchButton.setEnabled(
                        cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                                && cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA));
            } catch (Exception e) {
                Log.e("Pose", "Errore fotocamera", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindCamera() {
        if (cameraProvider == null) return;
        try {
            boolean front = useFront;
            ImageAnalysis analysis = new ImageAnalysis.Builder()
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build();
            analysis.setAnalyzer(executor, image -> analyze(image, front));
            cameraProvider.unbindAll();
            cameraProvider.bindToLifecycle(this,
                    front ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA,
                    analysis);
        } catch (Exception e) {
            Log.e("Pose", "Errore fotocamera", e);
        }
    }

    private void analyze(ImageProxy image, boolean mirror) {
        try {
            Matrix transform = new Matrix();
            transform.postRotate(image.getImageInfo().getRotationDegrees());
            // effetto specchio per la fotocamera anteriore (dopo la rotazione)
            if (mirror) transform.postScale(-1, 1);
            Bitmap raw = image.toBitmap();
            Bitmap frame = Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), transform, true);
            List<PoseDetector.Person> people = detector.detect(frame);

            PoseDetector.Person mainPerson = people.isEmpty() ? null : people.get(0);
            squatCounter.process(mainPerson);
            pushUpCounter.process(mainPerson);

            runOnUiThread(() -> {
                poseView.show(frame, people, mirror);
                updateSquatUI();
                updatePushUpUI();
            });
        } catch (Exception e) {
            Log.e("Pose", "Errore inferenza", e);
        } finally {
            image.close();
        }
    }

    private void updateSquatUI() {
        if (tvSquatCount != null) {
            tvSquatCount.setText(String.valueOf(squatCounter.getCount()));
        }
        if (tvSquatState != null) {
            tvSquatState.setText(squatCounter.getCurrentState().getLabel());
            if (squatCounter.getCurrentState() == SquatCounter.State.DOWN) {
                tvSquatState.setTextColor(0xFFFFC107); // Giallo
            } else {
                tvSquatState.setTextColor(0xFFFFFFFF); // Bianco
            }
        }
    }

    private void updatePushUpUI() {
        if (tvPushUpCount != null) {
            tvPushUpCount.setText(String.valueOf(pushUpCounter.getCount()));
        }
        if (tvPushUpState != null) {
            tvPushUpState.setText(pushUpCounter.getCurrentState().getLabel());
            if (pushUpCounter.getCurrentState() == PushUpCounter.State.DOWN) {
                tvPushUpState.setTextColor(0xFFFFC107); // Giallo
            } else {
                tvPushUpState.setTextColor(0xFFFFFFFF); // Bianco
            }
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
