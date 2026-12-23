package com.ilm.sandwich.ui;

/**
 * SmartNavi 3.0.0: what to show when the location permission is missing.
 * Pure logic (no Android calls) so it can be unit tested.
 */
public final class LocationGate {

    public enum State {
        /** Precise location allowed: go on. */
        GRANTED,
        /** Nothing allowed, Android will still show its window: explain + "Allow location". */
        DENIED_CAN_ASK,
        /** Nothing allowed and Android will not ask again ("Don't allow" twice / "don't ask again"): explain + steps + "Open settings". */
        DENIED_FOREVER,
        /** Only approximate location allowed (Android 12+), can ask again for precise. */
        APPROXIMATE_CAN_ASK,
        /** Only approximate location allowed and Android will not ask again: steps + "Open settings". */
        APPROXIMATE_FOREVER
    }

    private LocationGate() {
    }

    /**
     * Call only AFTER Android answered a permission request (or on return from the settings),
     * because before the first request "showRationale" is false too.
     *
     * @param fine          ACCESS_FINE_LOCATION granted
     * @param coarse        ACCESS_COARSE_LOCATION granted
     * @param showRationale shouldShowRequestPermissionRationale(ACCESS_FINE_LOCATION)
     */
    public static State classify(boolean fine, boolean coarse, boolean showRationale) {
        if (fine) return State.GRANTED;
        if (coarse) return showRationale ? State.APPROXIMATE_CAN_ASK : State.APPROXIMATE_FOREVER;
        return showRationale ? State.DENIED_CAN_ASK : State.DENIED_FOREVER;
    }

    /** True when the button should open the app settings instead of asking again. */
    public static boolean needsSettings(State s) {
        return s == State.DENIED_FOREVER || s == State.APPROXIMATE_FOREVER;
    }

    public static boolean isApproximate(State s) {
        return s == State.APPROXIMATE_CAN_ASK || s == State.APPROXIMATE_FOREVER;
    }
}
