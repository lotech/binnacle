package app.binnacle;

import android.bluetooth.BluetoothAdapter;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

/**
 * Keep Bluetooth on while the car sleeps (owner OK 9 Dec 2026). When the car sleeps, the unit's
 * car service turns airplane mode on and the dash's Android Bluetooth off, and only turns it back
 * on once the car wakes. A Tesla that woke first then took the owner's iPhone, its second device,
 * and kept it (car, 9 Dec: CarPlay music and a call went the wrong way). With this switch on, when
 * Android Bluetooth goes off while the screen is off, the dash turns it back on AFTER_MS later, at
 * most TRIES times per sleep, so it is there when the car looks for it.
 *
 * Only Android's own turn-Bluetooth-on call, the same one the car service makes at wake: never
 * turns Bluetooth off, restarts it, pairs, unpairs or connects; leaves airplane mode, Wi-Fi and the
 * stock Bluetooth module alone; nothing reaches the car or the MCU. Only for an off that comes
 * with the car's sleep (within WITH_SLEEP_MS of airplane mode going on, or with the screen
 * already off), and the try only once the screen is off; an off by hand is left alone. Only with
 * Binnacle's CarPlay installed. Off by default; the Unit tab's
 * switch turns it off again; listed in docs/UNIT-CHANGES.md. The third Bluetooth exception after
 * BluetoothName and PhoneAlerts, pinned in both guards (test_guards.sh has cases).
 */
final class BluetoothKeepOn {
    private BluetoothKeepOn() {}

    static final String KEY = "bt_keep_on";
    static final boolean DEFAULT = false;
    /** Wait after Bluetooth goes off: the car service turns it off as part of a longer sleep step. */
    static final long AFTER_MS = 5_000;
    /** Tries per sleep (reset at screen-on): never a fight with something that keeps turning it off. */
    static final int TRIES = 3;

    private static final String TAG = "binnacle";

    /** The one place Bluetooth is turned on: only with the switch on, the screen off and tries left. */
    private static void turnOn(Context context, SharedPreferences prefs, PowerManager power, int[] tries) {
        if (!prefs.getBoolean(KEY, DEFAULT)) return;
        if (power == null || power.isInteractive()) return;   // only while the car sleeps
        if (!UnitSetup.installed(context, UnitSetup.XCERTPLAY)) return;   // only for Binnacle's CarPlay's Bluetooth
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null || a.isEnabled() || tries[0] >= TRIES) return;
        if (a.getState() != BluetoothAdapter.STATE_OFF) return;   // already turning on (or off): look again later
        tries[0]++;
        boolean asked = a.enable();
        tries[1] = asked ? 1 : 0;   // accepted: the stack is turning on, so no second try for this off
        Log.i(TAG, "keep Bluetooth on: turned back on while the car sleeps (" + tries[0] + " of " + TRIES + (asked ? ")" : ", refused)"));
    }

    /**
     * How soon after airplane mode goes on a Bluetooth off counts as the car going to sleep (the
     * car service turns airplane mode on, then Bluetooth off, at each sleep, maybe before the
     * screen goes off). An off by hand, with airplane mode left alone, is never undone.
     */
    static final long WITH_SLEEP_MS = 10_000;
    /** And the screen going off at most this long after that off. */
    static final long SCREEN_AFTER_MS = 60_000;

    /** Called once from DashApp.onCreate. */
    static void start(final Context context, final SharedPreferences prefs) {
        final Handler main = new Handler(Looper.getMainLooper());
        final PowerManager power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        // held from the arm until the try: with the screen off the unit may suspend, and the
        // delayed try would then wait for the wake (when the car service turns Bluetooth on anyway)
        final PowerManager.WakeLock awake = power == null ? null
                : power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "binnacle:keep-bluetooth-on");
        if (awake != null) awake.setReferenceCounted(false);   // one hold, however often it is armed
        final int[] tries = {0, 0};   // tries this sleep; whether the last one was accepted
        final long[] airplaneOn = {-1};
        final boolean[] sleepOff = {false};   // Bluetooth went off with the car's sleep, since the last on
        final long[] offAt = {-1};
        final Runnable turnOn = new Runnable() {
            @Override public void run() {
                turnOn(context, prefs, power, tries);
                // refused (or not tried yet): look again while tries are left (no second off would come)
                BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
                if (a != null && a.getState() == BluetoothAdapter.STATE_OFF && tries[1] == 0 && tries[0] < TRIES
                        && power != null && !power.isInteractive() && prefs.getBoolean(KEY, DEFAULT)
                        && UnitSetup.installed(context, UnitSetup.XCERTPLAY)) {
                    if (awake != null) awake.acquire(AFTER_MS + 5_000);
                    main.postDelayed(this, AFTER_MS);
                    return;
                }
                if (awake != null && awake.isHeld()) awake.release();
            }
        };
        final Runnable arm = new Runnable() {
            @Override public void run() {
                if (!prefs.getBoolean(KEY, DEFAULT) || tries[0] >= TRIES) return;
                if (power == null || power.isInteractive()) return;   // the screen-off below arms it then
                main.removeCallbacks(turnOn);
                tries[1] = 0;
                if (awake != null) awake.acquire(AFTER_MS + 5_000);   // released after the try, or times out
                main.postDelayed(turnOn, AFTER_MS);
            }
        };
        IntentFilter filter = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        filter.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        context.getApplicationContext().registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                long now = SystemClock.elapsedRealtime();
                String action = i.getAction();
                if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    tries[0] = 0;
                    sleepOff[0] = false;
                    main.removeCallbacks(turnOn);
                    if (awake != null && awake.isHeld()) awake.release();
                    return;
                }
                if (Intent.ACTION_AIRPLANE_MODE_CHANGED.equals(action)) {
                    airplaneOn[0] = i.getBooleanExtra("state", false) ? now : -1;
                    return;
                }
                if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    // Bluetooth went off with the sleep just before the screen (a minute at most: an
                    // airplane mode turned on by hand long before is not the car sleeping)
                    if (sleepOff[0] && now - offAt[0] <= SCREEN_AFTER_MS) arm.run();
                    return;
                }
                int state = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1);
                if (state == BluetoothAdapter.STATE_ON) { sleepOff[0] = false; return; }
                if (state != BluetoothAdapter.STATE_OFF) return;
                offAt[0] = now;
                // the car going to sleep: airplane mode just went on, or the screen is already off
                // (nobody can turn Bluetooth off by hand then)
                boolean screenOff = power != null && !power.isInteractive();
                sleepOff[0] = screenOff || (airplaneOn[0] >= 0 && now - airplaneOn[0] <= WITH_SLEEP_MS);
                if (sleepOff[0]) arm.run();
            }
        }, filter, null, main);
    }
}
