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


    private static final int[][] LIMBS = {
            // Arti: {inizio, centro, fine}. In COCO "sinistra" e "destra" sono quelle della persona
            {5, 7, 9},      // braccio sinistro: spalla, gomito, polso
            {6, 8, 10},     // braccio destro
            {11, 13, 15},   // gamba sinistra: anca, ginocchio, caviglia
            {12, 14, 16}};  // gamba destra
    private static final String[] LIMB_NAMES = {"ArmL", "ArmR", "LegL", "LegR"};
    // Nomi scambiati: se l'immagine è specchiata, il modello inverte i lati
    private static final String[] LIMB_NAMES_MIRRORED = {"ArmR", "ArmL", "LegR", "LegL"};

    // Metti false per nascondere le etichette degli arti
    private boolean showLimbLabel = true;
    // Metti false per nascondere i numeri dentro i pallini
    private boolean showPointNumber = true;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap frame;
    private List<PoseDetector.Person> people = new ArrayList<>();
    private boolean mirrored = false;

    public PoseView(Context context, AttributeSet attrs) {
        super(context, attrs);
        if (isInEditMode()) loadPreview(); // solo nell'anteprima di Android Studio
    }

    private void loadPreview() {
        frame = Bitmap.createBitmap(480, 640, Bitmap.Config.ARGB_8888);
        frame.eraseColor(Color.DKGRAY);

        PoseDetector.Person p = new PoseDetector.Person();
        p.score = 0.86f;
        p.box = new RectF(100, 80, 380, 580);
        // persona di fronte: la sua sinistra sta a destra nell'immagine
        float[][] xy = {
                {240,130},{252,120},{228,120},{266,128},{214,128},
                {285,200},{195,200},{320,270},{160,270},{345,340},{135,340},
                {270,340},{210,340},{280,440},{200,440},{285,550},{195,550}};
        for (int i = 0; i < 17; i++) {
            p.points[i] = new float[]{xy[i][0], xy[i][1], 1f};
        }
        people = Collections.singletonList(p);
    }

    public void show(Bitmap frame, List<PoseDetector.Person> people, boolean mirrored) {
        this.frame = frame;
        this.people = people;
        this.mirrored = mirrored;
        invalidate();
    }

    public void setShowLimbLabel(boolean show) {
        showLimbLabel = show;
        invalidate();
    }

    public void setShowPointNumber(boolean show) {
        showPointNumber = show;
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
            drawPoints(canvas, p);
            paint.setColor(Color.RED);
            paint.setTextSize(20);
            canvas.drawText(String.format(Locale.US, "person %.2f", p.score),
                    p.box.left, Math.max(20, p.box.top - 5), paint);

            if (showLimbLabel) drawLimbLabels(canvas, p);
        }
    }

    // Pallini dei punti, con il numero COCO (0-16) se richiesto
    private void drawPoints(Canvas canvas, PoseDetector.Person p) {
        float radius = showPointNumber ? 9 : 4; // più grandi per contenere il numero
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(11);
        paint.setTextAlign(Paint.Align.CENTER);
        float textOffset = -(paint.ascent() + paint.descent()) / 2; // centra in verticale

        for (int i = 0; i < p.points.length; i++) {
            float[] k = p.points[i];
            if (k[2] <= 0.5f) continue;
            paint.setColor(Color.RED);
            canvas.drawCircle(k[0], k[1], radius, paint);
            if (!showPointNumber) continue;

            // immagine specchiata: scambia sinistra (dispari) e destra (pari)
            int number = i;
            if (mirrored && i > 0) number = (i % 2 == 1) ? i + 1 : i - 1;
            paint.setColor(Color.WHITE);
            canvas.drawText(String.valueOf(number), k[0], k[1] + textOffset, paint);
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }

    // Una sola etichetta per arto, a metà della riga e verso l'esterno del corpo
    private void drawLimbLabels(Canvas canvas, PoseDetector.Person p) {
        String[] names = mirrored ? LIMB_NAMES_MIRRORED : LIMB_NAMES;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.YELLOW);
        paint.setTextSize(18);
        paint.setShadowLayer(3, 1, 1, Color.BLACK); // leggibile su sfondi chiari

        for (int i = 0; i < LIMBS.length; i++) {
            float[] start = p.points[LIMBS[i][0]];
            float[] middle = p.points[LIMBS[i][1]];
            float[] end = p.points[LIMBS[i][2]];

            // preferisce il segmento alto; se non è visibile usa quello basso
            float[] a, b;
            if (start[2] > 0.5f && middle[2] > 0.5f) { a = start; b = middle; }
            else if (middle[2] > 0.5f && end[2] > 0.5f) { a = middle; b = end; }
            else continue; // nessuna riga disegnata, nessuna etichetta

            float x = (a[0] + b[0]) / 2;
            float y = (a[1] + b[1]) / 2;
            boolean onLeft = x < p.box.centerX();
            paint.setTextAlign(onLeft ? Paint.Align.RIGHT : Paint.Align.LEFT);
            canvas.drawText(names[i], onLeft ? x - 12 : x + 12, y, paint);
        }

        // ripristina il Paint per la persona successiva
        paint.clearShadowLayer();
        paint.setTextAlign(Paint.Align.LEFT);
    }
}