package app.binnacle;

/** Plain-Java checks for the CarPlay status line's detail text (run by tests/run.sh). */
public class CarPlayStageTest {
    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) {
        String bt = "Could not open iAP2 over Bluetooth with any of 1 bonded PHONE_SMART devices";
        check("Bluetooth retry", "Waiting for iPhone…".equals(CarPlayStage.detail("Failed: " + bt)));
        check("Bluetooth reconnect", "Waiting for iPhone…".equals(CarPlayStage.detail("Reconnecting after Failed: " + bt)));
        check("other retry", "Trying again…".equals(CarPlayStage.detail("Failed: AirPlay iAP tunnel closed")));
        check("dash's own Bluetooth off", "Bluetooth is off".equals(CarPlayStage.detail("Failed: Bluetooth is not enabled")));
        check("transport error retry", "Trying again…".equals(
                CarPlayStage.detail("Reconnecting after CarPlay transport error: Connection reset by peer")));
        check("session ended retry", "Trying again…".equals(CarPlayStage.detail("CarPlay session ended; reconnecting")));
        check("settings closed is not a retry",
                "Reconnecting after settings".equals(CarPlayStage.detail("Reconnecting after settings")));
        check("normal stage as is", "Starting wireless hotspot".equals(CarPlayStage.detail("Starting wireless hotspot")));
        check("no stage", "".equals(CarPlayStage.detail(null)) && "".equals(CarPlayStage.detail("")));
        if (failures > 0) {
            System.out.println(failures + " failed");
            System.exit(1);
        }
        System.out.println("all CarPlay stage checks passed");
    }
}
