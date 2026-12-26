package com.rebuale.rightweight;


import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.View;
import java.util.*;

public class PoseView extends View {
    // Coppie di punti COCO da collegare
    private static final int[][] BONES = {
            {0,1},{0,2},{1,3},{2,4},{5,6},{5,7},{7,9},{6,8},{8,10},
            {5,11},{6,12},{11,12},{11,13},{13,15},{12,14},{14,16}};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap frame;
    private List<PoseDetector.Person> people = new ArrayList<>();

    public PoseView(Context context, AttributeSet attrs) { super(context, attrs); }

    public void show(Bitmap frame, List<PoseDetector.Person> people) {
        this.frame = frame;
        this.people = people;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (frame == null) return;
        float s = Math.min((float) getWidth() / frame.getWidth(), (float) getHeight() / frame.getHeight());
        canvas.translate((getWidth() - frame.getWidth() * s) / 2, (getHeight() - frame.getHeight() * s) / 2);
        canvas.scale(s, s);
        canvas.drawBitmap(frame, 0, 0, null);

        for (PoseDetector.Person p : people) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3);
            paint.setColor(Color.CYAN);
            canvas.drawRect(p.box, paint);
            paint.setColor(Color.GREEN);
            for (int[] b : BONES) {
                float[] a = p.points[b[0]], c = p.points[b[1]];
                if (a[2] > 0.5f && c[2] > 0.5f) canvas.drawLine(a[0], a[1], c[0], c[1], paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.RED);
            for (float[] k : p.points) if (k[2] > 0.5f) canvas.drawCircle(k[0], k[1], 4, paint);
            paint.setTextSize(20);
            canvas.drawText(String.format(Locale.US, "person %.2f", p.score),
                    p.box.left, Math.max(20, p.box.top - 5), paint);
        }
    }
}
