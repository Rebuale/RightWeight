package com.rebuale.rightweight;

public class PushUpCounter {

    public enum State {
        UP("Braccia stese"),
        DOWN("Flessione");

        private final String label;

        State(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private int count = 0;
    private State currentState = State.UP;
    private boolean isPushingDown = false;

    public void reset() {
        count = 0;
        currentState = State.UP;
        isPushingDown = false;
    }

    public int getCount() {
        return count;
    }

    public State getCurrentState() {
        return currentState;
    }

    /**
     * Elabora i punti chiave della persona per aggiornare lo stato delle flessioni (push-ups).
     * Punti COCO per le braccia:
     * - Spalla: 6 (Destra), 5 (Sinistra)
     * - Gomito: 8 (Destro), 7 (Sinistro)
     * - Polso: 10 (Destro), 9 (Sinistro)
     * Punti COCO per il corpo/gambe:
     * - Anca: 12 (Destra), 11 (Sinistra)
     * - Ginocchio: 14 (Destro), 13 (Sinistro)
     * - Caviglia: 16 (Destra), 15 (Sinistra)
     *
     * @param person La persona rilevata dal PoseDetector
     * @return true se una nuova flessione completa è stata registrata in questo frame.
     */
    public boolean process(PoseDetector.Person person) {
        if (person == null) return false;

        boolean hasRightArm = hasConfidence(6, 8, 10, person);
        boolean hasLeftArm = hasConfidence(5, 7, 9, person);

        if (!hasRightArm && !hasLeftArm) return false;

        // Verifica la postura: la persona deve essere sdraiata (corpo orizzontale)
        // e polso e caviglia/corpo devono essere allo stesso livello (sul pavimento).
        if (!isPushUpPosture(person)) {
            currentState = State.UP;
            isPushingDown = false;
            return false;
        }

        boolean rightArmDown = hasRightArm && checkArmDown(6, 8, 10, person);
        boolean leftArmDown = hasLeftArm && checkArmDown(5, 7, 9, person);

        boolean isDown;
        if (hasRightArm && hasLeftArm) {
            isDown = rightArmDown && leftArmDown;
        } else {
            isDown = rightArmDown || leftArmDown;
        }

        boolean rightArmUp = hasRightArm && checkArmUp(6, 8, 10, person);
        boolean leftArmUp = hasLeftArm && checkArmUp(5, 7, 9, person);

        boolean isUp;
        if (hasRightArm && hasLeftArm) {
            isUp = rightArmUp && leftArmUp;
        } else {
            isUp = rightArmUp || leftArmUp;
        }

        if (isDown) {
            isPushingDown = true;
            currentState = State.DOWN;
        } else if (isUp) {
            currentState = State.UP;
            if (isPushingDown) {
                count++;
                isPushingDown = false;
                return true;
            }
        }

        return false;
    }

    private boolean hasConfidence(int shoulderIdx, int elbowIdx, int wristIdx, PoseDetector.Person person) {
        float[] shoulder = person.points[shoulderIdx];
        float[] elbow = person.points[elbowIdx];
        float[] wrist = person.points[wristIdx];
        return shoulder[2] >= 0.4f && elbow[2] >= 0.4f && wrist[2] >= 0.4f;
    }

    private boolean checkArmDown(int shoulderIdx, int elbowIdx, int wristIdx, PoseDetector.Person person) {
        float[] shoulder = person.points[shoulderIdx];
        float[] elbow = person.points[elbowIdx];
        float[] wrist = person.points[wristIdx];

        if (shoulder[2] < 0.4f || elbow[2] < 0.4f || wrist[2] < 0.4f) {
            return false;
        }

        double angle = calculateAngle(shoulder, elbow, wrist);
        double distShoulderElbow = distance(shoulder, elbow);
        double distElbowWrist = distance(elbow, wrist);
        double dyShoulderElbow = Math.abs(shoulder[1] - elbow[1]);

        // Condizioni per "Flessione" (braccia piegate):
        // 1) Angolo al gomito piegato (<= 98°)
        // 2) Vista frontale: spalla e gomito sovrapposti (distanza spalla-gomito piccolissima rispetto all'avambraccio)
        boolean angleCondition = (angle <= 80.0);
        boolean overlapCondition = (distElbowWrist > 0) &&
                ((distShoulderElbow <= 0.45 * distElbowWrist) || (dyShoulderElbow <= 0.35 * distElbowWrist));

        return angleCondition || overlapCondition;
    }

    private boolean checkArmUp(int shoulderIdx, int elbowIdx, int wristIdx, PoseDetector.Person person) {
        float[] shoulder = person.points[shoulderIdx];
        float[] elbow = person.points[elbowIdx];
        float[] wrist = person.points[wristIdx];

        if (shoulder[2] < 0.4f || elbow[2] < 0.4f || wrist[2] < 0.4f) {
            return false;
        }

        double angle = calculateAngle(shoulder, elbow, wrist);
        double distShoulderElbow = distance(shoulder, elbow);
        double distElbowWrist = distance(elbow, wrist);

        // Condizioni per ritorno "Braccia stese":
        // 1) L'angolo ritorna quasi disteso (>= 155°)
        // 2) La distanza spalla-gomito è almeno uguale (o >= 80%) alla distanza dell'avambraccio (8-10)
        boolean angleCondition = (angle >= 155.0);
        boolean distanceCondition = (distElbowWrist > 0) && (distShoulderElbow >= 0.80 * distElbowWrist);

        return angleCondition || distanceCondition;
    }

    private double calculateAngle(float[] p1, float[] p2, float[] p3) {
        // Angolo nel punto p2 (Gomito) formato da p1 (Spalla) e p3 (Polso)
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
     * Verifica che la persona si trovi in posizione da flessione (push-up):
     * 1) Il corpo è in posizione orizzontale / sdraiata (non in piedi).
     * 2) I polsi e le caviglie (o altro punto inferiore del corpo) sono a un livello Y simile (vicini al terreno).
     */
    private boolean isPushUpPosture(PoseDetector.Person person) {
        float[] leftShoulder = person.points[5];
        float[] rightShoulder = person.points[6];
        float[] leftWrist = person.points[9];
        float[] rightWrist = person.points[10];

        float[] shoulder = getValidPoint(leftShoulder, rightShoulder);
        float[] wrist = getValidPoint(leftWrist, rightWrist);

        if (shoulder == null || wrist == null) {
            return false;
        }

        float[] lowerPoint = getLowerBodyPoint(person);
        if (lowerPoint == null) {
            // Se i punti inferiori non sono disponibili, verifichiamo la posizione relativa di spalla e polso
            double dxSW = Math.abs(shoulder[0] - wrist[0]);
            double dySW = Math.abs(shoulder[1] - wrist[1]);
            // Se il braccio è verticale e il polso è molto più in basso della spalla, la persona è in piedi
            return !(dySW > 1.5 * dxSW && (wrist[1] - shoulder[1]) > 50);
        }

        double dx = Math.abs(shoulder[0] - lowerPoint[0]);
        double dy = Math.abs(shoulder[1] - lowerPoint[1]);
        double bodyLength = Math.hypot(dx, dy);

        if (bodyLength == 0) return false;

        // 1. Controllo orientamento corpo ("corpo sdraiato"):
        // Per una persona in piedi, dy (distanza verticale) è molto maggiore di dx (distanza orizzontale).
        // L'angolo del corpo con l'orizzontale Math.toDegrees(Math.atan2(dy, dx)) è > 55° per una persona in piedi.
        double shoulderWidth = (leftShoulder[2] >= 0.4f && rightShoulder[2] >= 0.4f) ? distance(leftShoulder, rightShoulder) : 0;

        double bodyAngleWithHorizontal = Math.toDegrees(Math.atan2(dy, dx));
        boolean isHorizontalSideView = bodyAngleWithHorizontal <= 55.0;
        boolean isHorizontalFrontView = (shoulderWidth > 0) && (dy <= 1.8 * shoulderWidth);

        boolean isBodyHorizontal = isHorizontalSideView || isHorizontalFrontView;

        if (!isBodyHorizontal) {
            return false;
        }

        // 2. Controllo livello polso e caviglia ("stesso livello / per terra"):
        // In una flessione, il polso e la caviglia (o punto inferiore) sono vicini allo stesso livello Y.
        // In piedi, il polso è in alto (petto/vita) e la caviglia è in basso, rendendo |y_wrist - y_lower| molto grande.
        double wristLowerDiffY = Math.abs(wrist[1] - lowerPoint[1]);
        return wristLowerDiffY <= 0.45 * bodyLength;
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

    private float[] getLowerBodyPoint(PoseDetector.Person person) {
        // Caviglie (15, 16)
        float[] ankles = getValidPoint(person.points[15], person.points[16]);
        if (ankles != null) return ankles;

        // Ginocchia (13, 14)
        float[] knees = getValidPoint(person.points[13], person.points[14]);
        if (knees != null) return knees;

        // Anche (11, 12)
        return getValidPoint(person.points[11], person.points[12]);
    }
}
