package com.rebuale.rightweight;

import ai.onnxruntime.*;
import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.nio.FloatBuffer;
import java.util.*;

public class PoseDetector {
    public static class Person {
        public RectF box;
        public float score;
        public float[][] points = new float[17][3]; // x, y, confidenza
    }

    private final OrtEnvironment env = OrtEnvironment.getEnvironment();
    private final OrtSession session;
    private final String inputName;
    private final int size;

    public PoseDetector(Context context, String asset) throws Exception {
        try (InputStream in = context.getAssets().open(asset);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[65536];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            session = env.createSession(out.toByteArray(), new OrtSession.SessionOptions());
        }
        inputName = session.getInputNames().iterator().next();
        long[] shape = ((TensorInfo) session.getInputInfo().get(inputName).getInfo()).getShape();
        size = (int) shape[2];
    }

    public List<Person> detect(Bitmap frame) throws OrtException {
        // Letterbox: ridimensiona mantenendo le proporzioni, bordi grigi
        float scale = Math.min((float) size / frame.getWidth(), (float) size / frame.getHeight());
        float dx = (size - frame.getWidth() * scale) / 2f;
        float dy = (size - frame.getHeight() * scale) / 2f;
        Bitmap input = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(input);
        canvas.drawColor(Color.rgb(114, 114, 114));
        canvas.drawBitmap(frame, null,
                new RectF(dx, dy, size - dx, size - dy), new Paint(Paint.FILTER_BITMAP_FLAG));

        int area = size * size;
        int[] pixels = new int[area];
        input.getPixels(pixels, 0, size, 0, 0, size, size);
        float[] data = new float[3 * area]; // formato CHW, RGB, 0..1
        for (int i = 0; i < area; i++) {
            data[i] = Color.red(pixels[i]) / 255f;
            data[area + i] = Color.green(pixels[i]) / 255f;
            data[2 * area + i] = Color.blue(pixels[i]) / 255f;
        }

        try (OnnxTensor tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(data),
                new long[]{1, 3, size, size});
             OrtSession.Result result = session.run(Collections.singletonMap(inputName, tensor))) {
            float[][] out = ((float[][][]) result.get(0).getValue())[0];
            return decode(out, scale, dx, dy);
        }
    }

    // Gestisce sia l'uscita [N][57] (senza NMS) sia quella grezza [56][N]
    private List<Person> decode(float[][] out, float scale, float dx, float dy) {
        boolean raw = out.length == 56;
        int count = raw ? out[0].length : out.length;
        List<Person> found = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            float score = raw ? out[4][i] : out[i][4];
            if (score < 0.4f) continue;
            float[] row = new float[raw ? 56 : 57];
            for (int j = 0; j < row.length; j++) row[j] = raw ? out[j][i] : out[i][j];

            Person p = new Person();
            p.score = score;
            float x1 = row[0], y1 = row[1], x2 = row[2], y2 = row[3];
            if (raw) { // centro + dimensioni -> angoli
                x1 = row[0] - row[2] / 2; y1 = row[1] - row[3] / 2;
                x2 = row[0] + row[2] / 2; y2 = row[1] + row[3] / 2;
            }
            p.box = new RectF((x1 - dx) / scale, (y1 - dy) / scale,
                    (x2 - dx) / scale, (y2 - dy) / scale);
            int start = raw ? 5 : 6;
            for (int k = 0; k < 17; k++) {
                p.points[k][0] = (row[start + k * 3] - dx) / scale;
                p.points[k][1] = (row[start + k * 3 + 1] - dy) / scale;
                p.points[k][2] = row[start + k * 3 + 2];
            }
            found.add(p);
        }
        if (!raw) return found;

        // NMS: elimina i riquadri doppi
        found.sort((a, b) -> Float.compare(b.score, a.score));
        List<Person> kept = new ArrayList<>();
        for (Person p : found) {
            boolean duplicate = false;
            for (Person k : kept) if (iou(p.box, k.box) > 0.5f) { duplicate = true; break; }
            if (!duplicate) kept.add(p);
        }
        return kept;
    }

    private float iou(RectF a, RectF b) {
        float w = Math.max(0, Math.min(a.right, b.right) - Math.max(a.left, b.left));
        float h = Math.max(0, Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top));
        float inter = w * h;
        return inter / (a.width() * a.height() + b.width() * b.height() - inter + 1e-6f);
    }

    public void close() {
        try { session.close(); } catch (OrtException ignored) { }
    }
}
