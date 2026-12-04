package app.binnacle;

/** When CarPlay auto-connect counts someone at the car (CarState.someoneAtCar, BrakeWake; tests/run.sh). */
public class CarPlayAutoGateTest {
    static int fails;

    static void check(String name, boolean got, boolean want) {
        System.out.println((got == want ? "ok   " : "FAIL ") + name + (got == want ? "" : " (got " + got + ")"));
        if (got != want) fails++;
    }

    public static void main(String[] a) {
        int p = CarState.GEAR_P;
        check("parked wake, doors shut", CarState.someoneAtCar(0, p), false);
        check("doors not heard yet", CarState.someoneAtCar(-1, p), false);
        check("gear not heard yet", CarState.someoneAtCar(0, CarState.GEAR_UNKNOWN), false);
        check("driver's door (RHD)", CarState.someoneAtCar(0x80, p), true);
        check("front left door", CarState.someoneAtCar(0x40, p), true);
        check("rear right door", CarState.someoneAtCar(0x20, p), true);
        check("rear left door", CarState.someoneAtCar(0x10, p), true);
        check("boot only", CarState.someoneAtCar(0x08, p), false);
        check("frunk only", CarState.someoneAtCar(0x04, p), false);
        check("boot and driver's door", CarState.someoneAtCar(0x88, p), true);
        check("boot and frunk", CarState.someoneAtCar(0x0C, p), false);
        check("unlisted bit counts as a door", CarState.someoneAtCar(0x01, p), true);
        check("Drive", CarState.someoneAtCar(0, CarState.GEAR_D), true);
        check("Reverse", CarState.someoneAtCar(0, CarState.GEAR_R), true);
        check("Neutral", CarState.someoneAtCar(0, CarState.GEAR_N), false);
        BrakeWake w = new BrakeWake();
        check("one speed message (parked wake)", w.feed(1_000), false);
        check("second within the gap", w.feed(2_000), false);
        check("third within the gap: brake woke the car", w.feed(3_000), true);
        w = new BrakeWake();
        w.feed(0); w.feed(4_000);
        check("gap too long restarts the run", w.feed(9_500), false);
        check("run rebuilds after a gap", w.feed(10_000) || w.feed(11_000), true);
        w = new BrakeWake();
        w.feed(0); w.feed(100); w.reset();
        check("car slept: counting starts again", w.feed(200), false);
        w = new BrakeWake();
        check("stray messages minutes apart never count", w.feed(0) || w.feed(60_000) || w.feed(120_000), false);
        if (fails > 0) { System.out.println(fails + " failed"); System.exit(1); }
    }
}
