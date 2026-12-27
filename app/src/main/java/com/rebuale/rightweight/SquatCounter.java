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

        boolean rightLegDown = checkLegDown(12, 14, 16, person);
        boolean leftLegDown = checkLegDown(11, 13, 15, person);
        boolean isDown = rightLegDown || leftLegDown;

        boolean rightLegUp = checkLegUp(12, 14, 16, person);
        boolean leftLegUp = checkLegUp(11, 13, 15, person);
        boolean isUp = rightLegUp || leftLegUp;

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

    private boolean checkLegDown(int hipIdx, int kneeIdx, int ankleIdx, PoseDetector.Person person) {
        float[] hip = person.points[hipIdx];
        float[] knee = person.points[kneeIdx];
        float[] ankle = person.points[ankleIdx];

        // Richiede confidenza sufficiente per tutti e 3 i punti della gamba (soglia 0.4)
        if (hip[2] < 0.4f || knee[2] < 0.4f || ankle[2] < 0.4f) {
            return false;
        }

        double angle = calculateAngle(hip, knee, ankle);
        double distHipKnee = distance(hip, knee);
        double distKneeAnkle = distance(knee, ankle);
        double dyHipKnee = Math.abs(hip[1] - knee[1]);

        // Condizioni per "Mezzo Squat":
        // 1) Angolo 12-14-16 o 11-13-15 piegato (<= 100°)
        // 2) Vista frontale: 12 e 14 o 11 e 13 sovrapposti (distanza anca-ginocchio molto piccola rispetto alla tibia 14-16)
        boolean angleCondition = (angle <= 90.0);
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
}
