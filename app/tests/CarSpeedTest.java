package app.binnacle;

/** carspeed 255 is the CAN box's "no speed", never 255 km/h (issue #187; tests/run.sh). */
public class CarSpeedTest {
    static int fails;

    static void check(String name, int got, int want) {
        System.out.println((got == want ? "ok   " : "FAIL ") + name + (got == want ? "" : " (got " + got + ")"));
        if (got != want) fails++;
    }

    public static void main(String[] a) {
        check("real speed passes", CarState.speedFrom(87, 80, CarState.GEAR_D), 87);
        check("254 is still a speed", CarState.speedFrom(254, 250, CarState.GEAR_D), 254);
        check("charging in Park keeps 0", CarState.speedFrom(255, 0, CarState.GEAR_P), 0);
        check("wake-up blip before any speed stays unknown", CarState.speedFrom(255, -1, CarState.GEAR_UNKNOWN), -1);
        check("standing still in D keeps 0", CarState.speedFrom(255, 0, CarState.GEAR_D), 0);
        check("moving: unknown, not a stale number", CarState.speedFrom(255, 62, CarState.GEAR_D), -1);
        check("above 255 is no speed either", CarState.speedFrom(300, 0, CarState.GEAR_P), 0);
        check("next real reading after 255", CarState.speedFrom(1, 0, CarState.GEAR_D), 1);
        if (fails > 0) { System.out.println(fails + " failed"); System.exit(1); }
    }
}
