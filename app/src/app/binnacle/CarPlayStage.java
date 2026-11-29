package app.binnacle;

/**
 * The line under "Connecting to CarPlay" (and the centre's CarPlay chip): the CarPlay app's stage
 * text, except while it retries. Its retry stages are written for its own log ("Failed: Could not
 * open iAP2 over Bluetooth with any of 1 bonded PHONE_SMART devices"), which read as a failure on
 * the dash although the next try usually connects (car test, 30 Nov). Only the stopped-for-good
 * state says it failed.
 */
final class CarPlayStage {
    private CarPlayStage() {}

    /** The phone didn't answer over Bluetooth: the iPhone side, not the dash's own Bluetooth. */
    private static final String PHONE_NOT_ANSWERING = "Could not open iAP2 over Bluetooth";

    static String detail(String stage) {
        if (stage == null) return "";
        // "Reconnecting after settings" (settings closed) is not a retry; only failures are
        boolean retrying = stage.startsWith("Failed:") || stage.startsWith("Reconnecting after Failed:");
        if (!retrying) return stage;
        return stage.contains(PHONE_NOT_ANSWERING) ? "Waiting for iPhone…" : "Trying again…";
    }
}
