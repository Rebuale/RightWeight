package com.rebuale.rightweight;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class SquatCounterTest {

    private SquatCounter counter;

    @Before
    public void setUp() {
        counter = new SquatCounter();
    }

    private PoseDetector.Person createPerson(float hipY, float kneeY, float ankleY) {
        PoseDetector.Person p = new PoseDetector.Person();
        p.score = 0.9f;

        // Gamba destra: 12 (Anca), 14 (Ginocchio), 16 (Caviglia)
        p.points[12] = new float[]{100f, hipY, 0.9f};
        p.points[14] = new float[]{100f, kneeY, 0.9f};
        p.points[16] = new float[]{100f, ankleY, 0.9f};

        // Gamba sinistra: 11 (Anca), 13 (Ginocchio), 15 (Caviglia)
        p.points[11] = new float[]{80f, hipY, 0.9f};
        p.points[13] = new float[]{80f, kneeY, 0.9f};
        p.points[15] = new float[]{80f, ankleY, 0.9f};

        return p;
    }

    private PoseDetector.Person createPersonWithAngle(float kneeX, float kneeY) {
        PoseDetector.Person p = new PoseDetector.Person();
        p.score = 0.9f;

        // Anca a (100, 100), Caviglia a (100, 300)
        // Ginocchio piegato a destra: (200, 200) -> forma un angolo retto (90 gradi)
        p.points[12] = new float[]{100f, 100f, 0.9f};
        p.points[14] = new float[]{kneeX, kneeY, 0.9f};
        p.points[16] = new float[]{100f, 300f, 0.9f};

        p.points[11] = new float[]{80f, 100f, 0.9f};
        p.points[13] = new float[]{kneeX - 20f, kneeY, 0.9f};
        p.points[15] = new float[]{80f, 300f, 0.9f};

        return p;
    }

    @Test
    public void testSquatCycle() {
        assertEquals(0, counter.getCount());
        assertEquals(SquatCounter.State.STANDING, counter.getCurrentState());

        // 1. In piedi: Anca y=100, Ginocchio y=200, Caviglia y=300 (distanze uguali, angolo 180°)
        PoseDetector.Person standingPerson = createPerson(100f, 200f, 300f);
        counter.process(standingPerson);

        assertEquals(0, counter.getCount());
        assertEquals(SquatCounter.State.STANDING, counter.getCurrentState());

        // 2. Mezzo squat (vista frontale: Anca scende vicina al ginocchio, y_hip=190, y_knee=200, y_ankle=300)
        PoseDetector.Person squattingPersonFront = createPerson(190f, 200f, 300f);
        counter.process(squattingPersonFront);

        assertEquals(0, counter.getCount());
        assertEquals(SquatCounter.State.DOWN, counter.getCurrentState());

        // 3. Ritorno in piedi
        counter.process(standingPerson);

        assertEquals(1, counter.getCount());
        assertEquals(SquatCounter.State.STANDING, counter.getCurrentState());
    }

    @Test
    public void testSquatWithKneeAngle() {
        assertEquals(0, counter.getCount());

        // 1. In piedi
        PoseDetector.Person standing = createPerson(100f, 200f, 300f);
        counter.process(standing);

        // 2. Angolo a 90° col ginocchio a (200, 200)
        PoseDetector.Person bentKneePerson = createPersonWithAngle(200f, 200f);
        counter.process(bentKneePerson);

        assertEquals(SquatCounter.State.DOWN, counter.getCurrentState());

        // 3. Ritorno in piedi
        counter.process(standing);

        assertEquals(1, counter.getCount());
        assertEquals(SquatCounter.State.STANDING, counter.getCurrentState());
    }

    @Test
    public void testPushUpPoseIgnoredForSquat() {
        assertEquals(0, counter.getCount());

        // Persona sdraiata a terra in posizione da flessione (push-up)
        PoseDetector.Person pushUpPerson = new PoseDetector.Person();
        pushUpPerson.score = 0.9f;
        pushUpPerson.points[5] = new float[]{100f, 300f, 0.9f}; // Spalla
        pushUpPerson.points[6] = new float[]{120f, 300f, 0.9f};
        pushUpPerson.points[11] = new float[]{300f, 305f, 0.9f}; // Anca
        pushUpPerson.points[12] = new float[]{320f, 305f, 0.9f};
        pushUpPerson.points[13] = new float[]{400f, 310f, 0.9f}; // Ginocchio
        pushUpPerson.points[14] = new float[]{420f, 310f, 0.9f};
        pushUpPerson.points[15] = new float[]{500f, 315f, 0.9f}; // Caviglia
        pushUpPerson.points[16] = new float[]{520f, 315f, 0.9f};

        counter.process(pushUpPerson);

        // Non deve entrare in stato DOWN né incrementare lo squat counter
        assertNotEquals(SquatCounter.State.DOWN, counter.getCurrentState());
        assertEquals(0, counter.getCount());
    }

    @Test
    public void testResetCounter() {
        PoseDetector.Person standing = createPerson(100f, 200f, 300f);
        PoseDetector.Person squatting = createPerson(190f, 200f, 300f);

        counter.process(standing);
        counter.process(squatting);
        counter.process(standing);

        assertEquals(1, counter.getCount());

        counter.reset();
        assertEquals(0, counter.getCount());
        assertEquals(SquatCounter.State.STANDING, counter.getCurrentState());
    }
}
