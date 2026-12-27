package com.rebuale.rightweight;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class PushUpCounterTest {

    private PushUpCounter counter;

    @Before
    public void setUp() {
        counter = new PushUpCounter();
    }

    /**
     * Crea una persona in posizione orizzontale (sdraiata da flessione).
     */
    private PoseDetector.Person createPushUpPerson(float shoulderY, float elbowY, float wristY) {
        PoseDetector.Person p = new PoseDetector.Person();
        p.score = 0.9f;

        // Braccio destro: 6 (Spalla), 8 (Gomito), 10 (Polso)
        p.points[6] = new float[]{100f, shoulderY, 0.9f};
        p.points[8] = new float[]{100f, elbowY, 0.9f};
        p.points[10] = new float[]{100f, wristY, 0.9f};

        // Braccio sinistro: 5 (Spalla), 7 (Gomito), 9 (Polso)
        p.points[5] = new float[]{80f, shoulderY, 0.9f};
        p.points[7] = new float[]{80f, elbowY, 0.9f};
        p.points[9] = new float[]{80f, wristY, 0.9f};

        // Anche (11, 12) e Caviglie (15, 16) in posizione orizzontale per terra
        p.points[12] = new float[]{300f, 300f, 0.9f};
        p.points[11] = new float[]{280f, 300f, 0.9f};
        p.points[16] = new float[]{500f, 300f, 0.9f};
        p.points[15] = new float[]{480f, 300f, 0.9f};

        return p;
    }

    /**
     * Crea una persona in posizione orizzontale con gomito piegato di lato (Flessione DOWN).
     */
    private PoseDetector.Person createPushUpPersonWithAngle(float elbowX, float elbowY) {
        PoseDetector.Person p = new PoseDetector.Person();
        p.score = 0.9f;

        // Spalla a (100, 300), Polso a (100, 300)
        // Gomito piegato a (200, 200) -> forma un angolo a 90°
        p.points[6] = new float[]{100f, 300f, 0.9f};
        p.points[8] = new float[]{elbowX, elbowY, 0.9f};
        p.points[10] = new float[]{100f, 300f, 0.9f};

        p.points[5] = new float[]{80f, 300f, 0.9f};
        p.points[7] = new float[]{elbowX - 20f, elbowY, 0.9f};
        p.points[9] = new float[]{80f, 300f, 0.9f};

        // Anche e Caviglie stese orizzontalmente
        p.points[12] = new float[]{300f, 300f, 0.9f};
        p.points[11] = new float[]{280f, 300f, 0.9f};
        p.points[16] = new float[]{500f, 300f, 0.9f};
        p.points[15] = new float[]{480f, 300f, 0.9f};

        return p;
    }

    /**
     * Crea una persona in PIEDI che piega le braccia.
     */
    private PoseDetector.Person createStandingPerson(float shoulderY, float elbowY, float wristY) {
        PoseDetector.Person p = new PoseDetector.Person();
        p.score = 0.9f;

        p.points[6] = new float[]{100f, shoulderY, 0.9f};
        p.points[8] = new float[]{100f, elbowY, 0.9f};
        p.points[10] = new float[]{100f, wristY, 0.9f};

        p.points[5] = new float[]{80f, shoulderY, 0.9f};
        p.points[7] = new float[]{80f, elbowY, 0.9f};
        p.points[9] = new float[]{80f, wristY, 0.9f};

        // In piedi: Anca a y=300, Caviglia a y=500 (in verticale sotto le spalle)
        p.points[12] = new float[]{100f, 300f, 0.9f};
        p.points[11] = new float[]{80f, 300f, 0.9f};
        p.points[16] = new float[]{100f, 500f, 0.9f};
        p.points[15] = new float[]{80f, 500f, 0.9f};

        return p;
    }

    @Test
    public void testPushUpCycle() {
        assertEquals(0, counter.getCount());
        assertEquals(PushUpCounter.State.UP, counter.getCurrentState());

        // 1. Braccia stese in posizione push-up: Spalla y=100, Gomito y=200, Polso y=300
        PoseDetector.Person armExtendedPerson = createPushUpPerson(100f, 200f, 300f);
        counter.process(armExtendedPerson);

        assertEquals(0, counter.getCount());
        assertEquals(PushUpCounter.State.UP, counter.getCurrentState());

        // 2. Flessione (gomito piegato)
        PoseDetector.Person pushUpPersonDown = createPushUpPersonWithAngle(200f, 200f);
        counter.process(pushUpPersonDown);

        assertEquals(0, counter.getCount());
        assertEquals(PushUpCounter.State.DOWN, counter.getCurrentState());

        // 3. Ritorno a braccia stese
        counter.process(armExtendedPerson);

        assertEquals(1, counter.getCount());
        assertEquals(PushUpCounter.State.UP, counter.getCurrentState());
    }

    @Test
    public void testPushUpWithElbowAngle() {
        assertEquals(0, counter.getCount());

        // 1. Braccia stese
        PoseDetector.Person extended = createPushUpPerson(100f, 200f, 300f);
        counter.process(extended);

        // 2. Angolo a 90° col gomito a (200, 200)
        PoseDetector.Person bentElbowPerson = createPushUpPersonWithAngle(200f, 200f);
        counter.process(bentElbowPerson);

        assertEquals(PushUpCounter.State.DOWN, counter.getCurrentState());

        // 3. Ritorno a braccia stese
        counter.process(extended);

        assertEquals(1, counter.getCount());
        assertEquals(PushUpCounter.State.UP, counter.getCurrentState());
    }

    @Test
    public void testStandingPersonIgnored() {
        assertEquals(0, counter.getCount());

        // Persona in piedi con braccia stese
        PoseDetector.Person standingUp = createStandingPerson(100f, 200f, 300f);
        counter.process(standingUp);
        assertEquals(PushUpCounter.State.UP, counter.getCurrentState());

        // Persona in piedi che piega le braccia
        PoseDetector.Person standingBent = createStandingPerson(190f, 200f, 300f);
        counter.process(standingBent);

        // Non deve entrare in stato DOWN né incrementare il conteggio
        assertNotEquals(PushUpCounter.State.DOWN, counter.getCurrentState());
        assertEquals(0, counter.getCount());
    }

    @Test
    public void testResetCounter() {
        PoseDetector.Person extended = createPushUpPerson(100f, 200f, 300f);
        PoseDetector.Person pushUp = createPushUpPersonWithAngle(200f, 200f);

        counter.process(extended);
        counter.process(pushUp);
        counter.process(extended);

        assertEquals(1, counter.getCount());

        counter.reset();
        assertEquals(0, counter.getCount());
        assertEquals(PushUpCounter.State.UP, counter.getCurrentState());
    }
}
