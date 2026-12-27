package com.rebuale.rightweight;

public class SquatCounter {

    public enum State {
        STANDING("In piedi"),
        DOWN("Mezzo squat");

        private final String label;

        State(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private int count = 0;
    private State currentState = State.STANDING;
    private boolean isSquattingDown = false;

    public void reset() {
        count = 0;
        currentState = State.STANDING;
        isSquattingDown = false;
    }

    public int getCount() {
        return count;
    }

    public State getCurrentState() {
        return currentState;
    }

    /**
     * Elabora i punti chiave della persona per aggiornare lo stato dello squat.
     * @param person La persona rilevata dal PoseDetector
     * @return true se un nuovo squat completo è stato registrato in questo frame.
     */
    public boolean process(PoseDetector.Person person) {
        if (person == null) return false;

        boolean hasRightLeg = hasConfidence(12, 14, 16, person);
        boolean hasLeftLeg = hasConfidence(11, 13, 15, person);

        if (!hasRightLeg && !hasLeftLeg) return false;

        // Verifica che la persona sia eretta/in piedi (postura verticale per lo squat)
        // ed evita di contare squat quando la persona è sdraiata a terra (push-up).
        if (!isStandingPosture(person)) {
            currentState = State.STANDING;
            isSquattingDown = false;
            return false;
        }

        boolean rightLegDown = hasRightLeg && checkLegDown(12, 14, 16, person);
        boolean leftLegDown = hasLeftLeg && checkLegDown(11, 13, 15, person);

        boolean isDown;
        if (hasRightLeg && hasLeftLeg) {
            isDown = rightLegDown && leftLegDown;
        } else {
            isDown = rightLegDown || leftLegDown;
        }

        boolean rightLegUp = hasRightLeg && checkLegUp(12, 14, 16, person);
        boolean leftLegUp = hasLeftLeg && checkLegUp(11, 13, 15, person);

        boolean isUp;
        if (hasRightLeg && hasLeftLeg) {
            isUp = rightLegUp && leftLegUp;
        } else {
            isUp = rightLegUp || leftLegUp;
        }

        if (isDown) {
            isSquattingDown = true;
            currentState = State.DOWN;
        } else if (isUp) {
            currentState = State.STANDING;
            if (isSquattingDown) {
                count++;
                isSquattingDown = false;
                return true;
            }
        }

        return false;
    }

    private boolean hasConfidence(int hipIdx, int kneeIdx, int ankleIdx, PoseDetector.Person person) {
        float[] hip = person.points[hipIdx];
        float[] knee = person.points[kneeIdx];
        float[] ankle = person.points[ankleIdx];
        return hip[2] >= 0.4f && knee[2] >= 0.4f && ankle[2] >= 0.4f;
    }

    private boolean checkLegDown(int hipIdx, int kneeIdx, int ankleIdx, PoseDetector.Person person) {
        float[] hip = person.points[hipIdx];
        float[] knee = person.points[kneeIdx];
        float[] ankle = person.points[ankleIdx];

        if (hip[2] < 0.4f || knee[2] < 0.4f || ankle[2] < 0.4f) {
            return false;
        }

        double angle = calculateAngle(hip, knee, ankle);
        double distHipKnee = distance(hip, knee);
        double distKneeAnkle = distance(knee, ankle);
        double dyHipKnee = Math.abs(hip[1] - knee[1]);

        // Condizioni per "Mezzo Squat":
        // 1) Angolo 12-14-16 o 11-13-15 piegato (<= 98°)
        // 2) Vista frontale: 12 e 14 o 11 e 13 sovrapposti (distanza anca-ginocchio molto piccola rispetto alla tibia 14-16)
        boolean angleCondition = (angle <= 98.0);
        boolean overlapCondition = (distKneeAnkle > 0) &&
                ((distHipKnee <= 0.45 * distKneeAnkle) || (dyHipKnee <= 0.35 * distKneeAnkle));

        return angleCondition || overlapCondition;
    }

    private boolean checkLegUp(int hipIdx, int kneeIdx, int ankleIdx, PoseDetector.Person person) {
        float[] hip = person.points[hipIdx];
        float[] knee = person.points[kneeIdx];
        float[] ankle = person.points[ankleIdx];

        if (hip[2] < 0.4f || knee[2] < 0.4f || ankle[2] < 0.4f) {
            return false;
        }

        double angle = calculateAngle(hip, knee, ankle);
        double distHipKnee = distance(hip, knee);
        double distKneeAnkle = distance(knee, ankle);

        // Condizioni per ritorno "In Piedi":
        // 1) L'angolo ritorna quasi disteso (>= 155°)
        // 2) La distanza anca-ginocchio è almeno uguale (o >= 85%) alla distanza della tibia (14-16)
        boolean angleCondition = (angle >= 155.0);
        boolean distanceCondition = (distKneeAnkle > 0) && (distHipKnee >= 0.80 * distKneeAnkle);

        return angleCondition || distanceCondition;
    }

    private double calculateAngle(float[] p1, float[] p2, float[] p3) {
        // Angolo nel punto p2 (Ginocchio) formato da p1 (Anca) e p3 (Caviglia)
        double v1x = p1[0] - p2[0];
        double v1y = p1[1] - p2[1];
        double v2x = p3[0] - p2[0];
        double v2y = p3[1] - p2[1];

        double dot = v1x * v2x + v1y * v2y;
        double mag1 = Math.hypot(v1x, v1y);
        double mag2 = Math.hypot(v2x, v2y);

        if (mag1 == 0 || mag2 == 0) return 180.0;

        double rawCos = dot / (mag1 * mag2);
        double cosAngle = Math.max(-1.0, Math.min(1.0, rawCos));
        return Math.toDegrees(Math.acos(cosAngle));
    }

    private double distance(float[] p1, float[] p2) {
        return Math.hypot(p1[0] - p2[0], p1[1] - p2[1]);
    }

    /**
     * Verifica che la persona sia in posizione eretta / verticale (idonea allo squat)
     * e non sdraiata in orizzontale a terra (es. durante una flessione/push-up).
     */
    private boolean isStandingPosture(PoseDetector.Person person) {
        float[] leftShoulder = person.points[5];
        float[] rightShoulder = person.points[6];
        float[] leftHip = person.points[11];
        float[] rightHip = person.points[12];
        float[] leftAnkle = person.points[15];
        float[] rightAnkle = person.points[16];

        float[] shoulder = getValidPoint(leftShoulder, rightShoulder);
        float[] hip = getValidPoint(leftHip, rightHip);
        float[] ankle = getValidPoint(leftAnkle, rightAnkle);

        if (shoulder == null && hip == null) {
            return false;
        }

        // Usiamo la spalla se disponibile, altrimenti l'anca come punto superiore
        float[] upperPoint = (shoulder != null) ? shoulder : hip;
        // Usiamo la caviglia se disponibile, altrimenti l'anca
        float[] lowerPoint = (ankle != null) ? ankle : ((shoulder != null) ? hip : null);

        if (lowerPoint == null || upperPoint == lowerPoint) {
            return true;
        }

        double dx = Math.abs(upperPoint[0] - lowerPoint[0]);
        double dy = Math.abs(upperPoint[1] - lowerPoint[1]);
        double length = Math.hypot(dx, dy);

        if (length == 0) return false;

        // 1. Il punto superiore (spalla/anca) deve essere fisicamente sopra il punto inferiore (caviglia)
        if (upperPoint[1] >= lowerPoint[1]) {
            return false;
        }

        // 2. In vista frontale da sdraiato (push-up), la distanza verticale tra spalle e caviglie è ridotta
        double shoulderWidth = (leftShoulder[2] >= 0.4f && rightShoulder[2] >= 0.4f) ? distance(leftShoulder, rightShoulder) : 0;
        if (shoulderWidth > 0 && dy <= 1.8 * shoulderWidth) {
            return false;
        }

        // 3. Controllo orientamento del corpo (in piedi vs sdraiato):
        // L'angolo del corpo con l'orizzontale deve essere > 55° (posizione eretta).
        // Per una persona sdraiata a terra (push-up), l'angolo è <= 55°.
        double bodyAngleWithHorizontal = Math.toDegrees(Math.atan2(dy, dx));
        return bodyAngleWithHorizontal > 55.0;
    }

    private float[] getValidPoint(float[] p1, float[] p2) {
        boolean valid1 = p1[2] >= 0.4f;
        boolean valid2 = p2[2] >= 0.4f;
        if (valid1 && valid2) {
            return new float[]{(p1[0] + p2[0]) / 2f, (p1[1] + p2[1]) / 2f, (p1[2] + p2[2]) / 2f};
        } else if (valid1) {
            return p1;
        } else if (valid2) {
            return p2;
        }
        return null;
    }
}
