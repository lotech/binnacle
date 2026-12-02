package app.binnacle;

import android.bluetooth.BluetoothAdapter;

/**
 * The dash's Bluetooth name (owner OK 2 Dec 2026): the built-in Android Bluetooth radio, which
 * the car and the iPhone see, is called "A007" from the factory. Unit setup can rename it to
 * "CarPlay" so the car's Bluetooth list says what it is. Pairing goes by the radio's address and
 * keys, not its name, so the car and the iPhone stay paired. A dash-local change, opt-in from Unit
 * setup, undone the same way (back to "A007"); listed in docs/UNIT-CHANGES.md.
 *
 * Only ever between those two names: a unit whose radio has any other name (a rebadged unit, or
 * one the owner renamed by hand) is left alone and isn't offered the change. Reads the name and
 * whether the radio is on; never turns Bluetooth on or off, scans, pairs or connects.
 * Pinned in both guards; test_guards.sh has cases for another name and another Bluetooth call.
 */
final class BluetoothName {
    private BluetoothName() {}

    static final String FACTORY = "A007";
    static final String NAME = "CarPlay";

    /** The radio's name, or null if Android Bluetooth is off or missing. */
    static String current() {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null || !a.isEnabled()) return null;
        return a.getName();
    }

    /** Offered on this unit: Android Bluetooth is on and has one of the two names. */
    static boolean applies() {
        String n = current();
        return FACTORY.equals(n) || NAME.equals(n);
    }

    static boolean isOn() {
        return NAME.equals(current());
    }

    /**
     * Renames the radio to "CarPlay" (on) or back to "A007" (off), and waits up to 3 s for Android to
     * report the new name (setName only queues it), so a read right after shows it. Throws if it
     * can't, or if the new name hasn't shown by then (so turning Android Bluetooth off stops there). Blocking: run it off the main thread.
     */
    static void set(boolean on) throws InterruptedException {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null || !a.isEnabled()) throw new IllegalStateException("Android Bluetooth is off");
        String to = on ? NAME : FACTORY;
        String now = a.getName();
        if (to.equals(now)) return;
        if (!FACTORY.equals(now) && !NAME.equals(now)) throw new IllegalStateException("Bluetooth has another name");
        if (!a.setName(to)) throw new IllegalStateException("Android refused the name");
        for (int i = 0; i < 30 && !to.equals(a.getName()); i++) Thread.sleep(100);
        if (!to.equals(a.getName())) throw new IllegalStateException("Android kept the old name");
    }
}
