package app.binnacle;

/**
 * The line under "Connecting to CarPlay" (and the centre's CarPlay chip): the CarPlay app's stage
 * text, except while it retries. Its retry stages are written for its own log ("Failed: Could not
 * open iAP2 over Bluetooth with any of 1 bonded PHONE_SMART devices", "Transport error;
 * reconnecting"), which read as a failure on the dash although the next try usually connects (car
 * test, 30 Nov). Known passing problems get a short line; any other failure keeps its reason
 * (without "Failed:"), so a problem the user can fix still shows. Only the stopped-for-good state
 * says it failed.
 */
final class CarPlayStage {
    private CarPlayStage() {}

    /** The phone didn't answer over Bluetooth: the iPhone side, not the dash's own Bluetooth. */
    private static final String PHONE_NOT_ANSWERING = "Could not open iAP2 over Bluetooth";
    /** The dash's own Bluetooth is off: a retry won't fix that, the user can. */
    private static final String BLUETOOTH_OFF = "Bluetooth is not enabled";

    /** Failures that pass by themselves: the link to the phone closed, and the next try reopens it. */
    private static final String[] PASSING = {
        "tunnel closed", "control channel closed", "Transport error", "session ended", "I/O failed",
    };

    static String detail(String stage) {
        if (stage == null) return "";
        if (!retrying(stage)) return stage;
        if (stage.contains(BLUETOOTH_OFF)) return "Bluetooth is off";
        if (stage.contains(PHONE_NOT_ANSWERING)) return "Waiting for iPhone…";
        if (stage.endsWith("; reconnecting")) return "Trying again…";
        for (String p : PASSING) if (stage.contains(p)) return "Trying again…";
        // anything else: its reason, as before, without the log's "Failed:" / "Reconnecting after"
        String reason = stage.startsWith("Reconnecting after ") ? stage.substring("Reconnecting after ".length()) : stage;
        if (reason.startsWith("Failed:")) reason = reason.substring("Failed:".length()).trim();
        return reason;
    }

    /** A stage of the CarPlay app's automatic retry ("Reconnecting after settings" is not one). */
    private static boolean retrying(String stage) {
        if (stage.startsWith("Failed:") || stage.endsWith("; reconnecting")) return true;
        return stage.startsWith("Reconnecting after ") && !stage.equals("Reconnecting after settings");
    }
}
