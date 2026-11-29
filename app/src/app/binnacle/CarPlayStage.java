package app.binnacle;

/**
 * The line under "Connecting to CarPlay" (and the centre's CarPlay chip): the CarPlay app's stage
 * text, except while it retries. Its retry stages are written for its own log ("Failed: Could not
 * open iAP2 over Bluetooth with any of 1 bonded PHONE_SMART devices", "Reconnecting after CarPlay
 * transport error: …"), which read as a failure on the dash although the next try usually
 * connects (car test, 30 Nov). Only the stopped-for-good state says it failed.
 */
final class CarPlayStage {
    private CarPlayStage() {}

    /** The phone didn't answer over Bluetooth: the iPhone side, not the dash's own Bluetooth. */
    private static final String PHONE_NOT_ANSWERING = "Could not open iAP2 over Bluetooth";
    /** The dash's own Bluetooth is off: a retry won't fix that, the user can. */
    private static final String BLUETOOTH_OFF = "Bluetooth is not enabled";

    static String detail(String stage) {
        if (stage == null) return "";
        if (!retrying(stage)) return stage;
        if (stage.contains(BLUETOOTH_OFF)) return "Bluetooth is off";
        return stage.contains(PHONE_NOT_ANSWERING) ? "Waiting for iPhone…" : "Trying again…";
    }

    /** A stage of the CarPlay app's automatic retry ("Reconnecting after settings" is not one). */
    private static boolean retrying(String stage) {
        if (stage.startsWith("Failed:") || stage.endsWith("; reconnecting")) return true;
        return stage.startsWith("Reconnecting after ") && !stage.equals("Reconnecting after settings");
    }
}
