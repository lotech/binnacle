package app.binnacle;

/**
 * The line under "Connecting to CarPlay": the CarPlay app's stage
 * text, except while it retries. Its retry stages are written for its own log ("Failed: Could not
 * open iAP2 over Bluetooth with any of 1 bonded PHONE_SMART devices", "Transport error;
 * reconnecting"), which read as a failure on the dash although the next try usually connects (car
 * test, 30 Nov). Known passing problems get a short line; any other failure keeps its reason
 * (without "Failed:"), so a problem the user can fix still shows. Only the stopped-for-good state
 * says it failed. While CarPlay connects behind the dash, the dock's CarPlay button pulses instead
 * (no chip, owner 1 Dec); this detail shows when the button opens the CarPlay window.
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

    /**
     * The iPhone is connected and CarPlay is ready to show. A session started behind the dash
     * (auto-connect, "Background") has no window, so it never reports streaming: it stays
     * "connecting" with this stage until CarPlay is shown (car, 1 Dec). The texts are
     * xcertplay's CarPlaySession.describe() (RunningWireless, WirelessActive, RunningControl).
     * Every teardown that keeps the state at "connecting" (restart, stop, settings) sets a new
     * stage first, so a stale "control running" doesn't outlive the session.
     */
    static boolean ready(String stage) {
        return "Wireless CarPlay control running".equals(stage) || "Wireless CarPlay active".equals(stage)
                || "CarPlay control running".equals(stage);
    }

    /** A stage of the CarPlay app's automatic retry ("Reconnecting after settings" is not one). */
    private static boolean retrying(String stage) {
        if (stage.startsWith("Failed:") || stage.endsWith("; reconnecting")) return true;
        return stage.startsWith("Reconnecting after ") && !stage.equals("Reconnecting after settings");
    }
}
