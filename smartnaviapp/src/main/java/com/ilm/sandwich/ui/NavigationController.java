package com.ilm.sandwich.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.Dot;
import com.google.android.gms.maps.model.Gap;
import com.google.android.gms.maps.model.JointType;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.gms.maps.model.RoundCap;
import com.ilm.sandwich.R;
import com.ilm.sandwich.tools.NavRoute;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * SmartNavi 2.6 navigation screen: route preview, turn card, step list, ETA panel,
 * route drawing and voice/vibration prompts. GoogleMap (the activity) owns the
 * position and the camera; this class owns everything the user sees of a route.
 */
public class NavigationController {

    /** What the activity has to do for us. */
    public interface Host {
        void speak(String text);
        void vibrate();
        boolean isSpeechOn();
        void setSpeechOn(boolean on);
        boolean isVibrationOn();
        /** Route closed by the user (End / X / back). */
        void onRouteEnded();
        /** Follow the user again. */
        void recenter();
        /** User moved the map (overview, step tap): stop following. */
        void stopFollow();
        /** New route from the current position to the same destination. */
        void reroute();
        void onNavigationStarted();
        void onArrived();
        /** Map direction mode changed: re-aim the camera. */
        void onHeadingModeChanged();
        void logEvent(String name);
    }

    public enum Mode { NONE, PREVIEW, ACTIVE }

    private static final int ROUTE_BLUE = Color.rgb(25, 181, 224);      // SmartNavi route blue
    private static final int ROUTE_CASING = Color.rgb(12, 112, 150);
    private static final int WALKED_GREY = Color.rgb(140, 150, 158);
    private static final double ANNOUNCE_M = 35;

    private final Activity act;
    private final GoogleMap map;
    private final Host host;
    private final float density;
    private final Locale locale;

    private final View turnCard, thenRow, controls, panel, preview, active, recenterBtn, rerouteBtn;
    private final ImageView turnIcon, thenIcon;
    private final TextView turnDistance, turnText, turnDetail;
    private final TextView destName, destAddress, previewSummary, etaTime, etaSub;
    private final ImageButton muteBtn, compassBtn;
    private final ListView stepList;
    private final View navBarSpacer;

    private Mode mode = Mode.NONE;
    private NavRoute route;
    private String destTitle = "";
    private boolean headingUp = false;
    private boolean following = true;
    private boolean offRouteSaid = false;
    private boolean arrivedHandled = false;
    private int navBarInset = 0;
    private int statusBarInset = 0;

    private Polyline remainingCasing, remainingLine, walkedLine;
    private final List<Marker> turnDots = new ArrayList<>();
    private BitmapDescriptor dotIcon, dotIconNext;
    private int dotNext = -1;
    private StepAdapter stepAdapter;

    public NavigationController(Activity act, GoogleMap map, Host host) {
        this.act = act;
        this.map = map;
        this.host = host;
        this.density = act.getResources().getDisplayMetrics().density;
        this.locale = Locale.getDefault();

        turnCard = act.findViewById(R.id.navTurnCard);
        thenRow = act.findViewById(R.id.navThenRow);
        controls = act.findViewById(R.id.navControls);
        panel = act.findViewById(R.id.navPanel);
        preview = act.findViewById(R.id.navPreview);
        active = act.findViewById(R.id.navActive);
        recenterBtn = act.findViewById(R.id.navRecenterBtn);
        rerouteBtn = act.findViewById(R.id.navRerouteBtn);
        turnIcon = act.findViewById(R.id.navTurnIcon);
        thenIcon = act.findViewById(R.id.navThenIcon);
        turnDistance = act.findViewById(R.id.navTurnDistance);
        turnText = act.findViewById(R.id.navTurnText);
        turnDetail = act.findViewById(R.id.navTurnDetail);
        destName = act.findViewById(R.id.navDestName);
        destAddress = act.findViewById(R.id.navDestAddress);
        previewSummary = act.findViewById(R.id.navPreviewSummary);
        etaTime = act.findViewById(R.id.navEtaTime);
        etaSub = act.findViewById(R.id.navEtaSub);
        muteBtn = act.findViewById(R.id.navMuteBtn);
        compassBtn = act.findViewById(R.id.navCompassBtn);
        stepList = act.findViewById(R.id.navStepList);
        navBarSpacer = act.findViewById(R.id.navPanelNavBarSpacer);

        act.findViewById(R.id.navStartBtn).setOnClickListener(v -> start());
        act.findViewById(R.id.navPreviewCloseBtn).setOnClickListener(v -> host.onRouteEnded());
        act.findViewById(R.id.navEndBtn).setOnClickListener(v -> host.onRouteEnded());
        act.findViewById(R.id.navStepsBtn).setOnClickListener(v -> toggleSteps());
        act.findViewById(R.id.navPreviewStepsBtn).setOnClickListener(v -> toggleSteps());
        act.findViewById(R.id.navEtaBox).setOnClickListener(v -> toggleSteps());
        act.findViewById(R.id.navOverviewBtn).setOnClickListener(v -> overview());
        act.findViewById(R.id.navTurnMain).setOnClickListener(v -> toggleSteps());
        recenterBtn.setOnClickListener(v -> host.recenter());
        rerouteBtn.setOnClickListener(v -> {
            host.logEvent("Navigation_Reroute");
            host.reroute();
        });
        muteBtn.setOnClickListener(v -> {
            boolean on = !host.isSpeechOn();
            host.setSpeechOn(on);
            updateMuteIcon(on);
            Toast.makeText(act, on ? R.string.nav_voice_on : R.string.nav_voice_off, Toast.LENGTH_SHORT).show();
        });
        compassBtn.setOnClickListener(v -> {
            headingUp = !headingUp;
            compassBtn.setBackgroundResource(headingUp ? R.drawable.nav_circle_white_on : R.drawable.nav_circle_white);
            Toast.makeText(act, headingUp ? R.string.nav_heading_up_on : R.string.nav_north_up, Toast.LENGTH_SHORT).show();
            host.onHeadingModeChanged();
        });

        panel.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> updatePadding());
        turnCard.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> updatePadding());

        dotIcon = BitmapDescriptorFactory.fromBitmap(dot(Color.WHITE, ROUTE_CASING, 13));
        dotIconNext = BitmapDescriptorFactory.fromBitmap(dot(act.getResources().getColor(R.color.nav_green), Color.WHITE, 17));
    }

    // ---------------- public API ----------------

    public Mode getMode() {
        return mode;
    }

    public boolean isOpen() {
        return mode != Mode.NONE;
    }

    public boolean isActive() {
        return mode == Mode.ACTIVE;
    }

    public boolean isHeadingUp() {
        return headingUp && mode == Mode.ACTIVE;
    }

    public void setInsets(int statusTop, int navBottom) {
        statusBarInset = statusTop;
        navBarInset = navBottom;
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) turnCard.getLayoutParams();
        lp.topMargin = statusTop + dp(8);
        turnCard.setLayoutParams(lp);
        ViewGroup.LayoutParams sp = navBarSpacer.getLayoutParams();
        sp.height = navBottom;
        navBarSpacer.setLayoutParams(sp);
        updatePadding();
    }

    /** A new route arrived. autoStart = go straight into navigation (reroute, other apps). */
    public void showRoute(NavRoute r, String title, String address, boolean autoStart) {
        clearMapObjects();
        route = r;
        destTitle = title == null || title.isEmpty() ? act.getString(R.string.nav_destination) : title;
        offRouteSaid = false;
        arrivedHandled = false;
        drawRoute();
        destName.setText(destTitle);
        String addr = address == null ? "" : address.replace("\n", ", ");
        destAddress.setText(addr);
        destAddress.setVisibility(addr.isEmpty() || addr.equals(destTitle) ? View.GONE : View.VISIBLE);
        previewSummary.setText(NavRoute.formatDuration(r.totalS) + "  ·  " + NavRoute.formatDistance(r.totalM, locale));
        stepAdapter = new StepAdapter();
        stepList.setAdapter(stepAdapter);
        stepList.setOnItemClickListener((p, v, pos, id) -> showStepOnMap(pos));
        stepList.setVisibility(View.GONE);
        if (autoStart) {
            start();
        } else {
            setMode(Mode.PREVIEW);
            overview();
        }
    }

    public void start() {
        if (route == null) return;
        setMode(Mode.ACTIVE);
        stepList.setVisibility(View.GONE);
        host.logEvent("Navigation_Started");
        host.onNavigationStarted();
        refresh(true);
    }

    /** Close everything (End route). */
    public void end() {
        clearMapObjects();
        route = null;
        setMode(Mode.NONE);
    }

    /** New position (dead reckoning step or GPS fix). */
    public void onPosition(double lat, double lng) {
        if (route == null || mode == Mode.NONE) return;
        boolean changed = route.update(lat, lng);
        if (mode == Mode.ACTIVE) {
            refresh(changed);
        } else {
            updateLines();
        }
    }

    /** Follow state from the activity (recenter pill shows when not following). */
    public void setFollowing(boolean f) {
        following = f;
        recenterBtn.setVisibility(!f && mode != Mode.NONE ? View.VISIBLE : View.GONE);
    }

    // ---------------- screen states ----------------

    private void setMode(Mode m) {
        mode = m;
        turnCard.setVisibility(m == Mode.ACTIVE ? View.VISIBLE : View.GONE);
        panel.setVisibility(m == Mode.NONE ? View.GONE : View.VISIBLE);
        preview.setVisibility(m == Mode.PREVIEW ? View.VISIBLE : View.GONE);
        active.setVisibility(m == Mode.ACTIVE ? View.VISIBLE : View.GONE);
        controls.setVisibility(m == Mode.NONE ? View.GONE : View.VISIBLE);
        muteBtn.setVisibility(m == Mode.ACTIVE ? View.VISIBLE : View.GONE);
        compassBtn.setVisibility(m == Mode.ACTIVE ? View.VISIBLE : View.GONE);
        if (m != Mode.ACTIVE) headingUpOff();
        updateMuteIcon(host.isSpeechOn());
        setFollowing(following);
        updatePadding();
    }

    private void headingUpOff() {
        if (headingUp) {
            headingUp = false;
            compassBtn.setBackgroundResource(R.drawable.nav_circle_white);
        }
    }

    private void refresh(boolean stepChanged) {
        if (route == null) return;
        updateLines();
        if (route.isArrived()) {
            showArrived();
            return;
        }
        int b = route.bannerStep();
        double toTurn = route.distToManeuverM();
        if (route.isOffRoute()) {
            turnIcon.setImageResource(R.drawable.nav_reroute);
            turnDistance.setText(R.string.nav_off_route);
            turnDistance.setTextSize(22);
            turnText.setText(destTitle);
            turnDetail.setVisibility(View.GONE);
            thenRow.setVisibility(View.GONE);
            rerouteBtn.setVisibility(View.VISIBLE);
            if (!offRouteSaid) {
                offRouteSaid = true;
                if (host.isSpeechOn()) host.speak(act.getString(R.string.nav_off_route));
                if (host.isVibrationOn()) host.vibrate();
            }
        } else {
            offRouteSaid = false;
            rerouteBtn.setVisibility(View.GONE);
            turnDistance.setTextSize(30);
            turnDistance.setText(NavRoute.formatDistance(toTurn, locale));
            if (b < 0) {
                turnIcon.setImageResource(R.drawable.nav_arrive);
                turnText.setText(destTitle);
                turnDetail.setVisibility(View.GONE);
                thenRow.setVisibility(View.GONE);
            } else {
                NavRoute.Step s = route.steps.get(b);
                turnIcon.setImageResource(b == 0 ? R.drawable.nav_straight : iconFor(s.maneuver, s.instruction));
                turnText.setText(s.instruction);
                turnDetail.setText(s.detail);
                turnDetail.setVisibility(s.detail.isEmpty() ? View.GONE : View.VISIBLE);
                // "Then": next manoeuvre comes within 60 m of this one
                if (b + 1 < route.steps.size() && s.lengthM < 60) {
                    NavRoute.Step n = route.steps.get(b + 1);
                    thenIcon.setImageResource(iconFor(n.maneuver, n.instruction));
                    thenRow.setVisibility(View.VISIBLE);
                } else if (b + 1 == route.steps.size() && s.lengthM < 60) {
                    thenIcon.setImageResource(R.drawable.nav_arrive);
                    thenRow.setVisibility(View.VISIBLE);
                } else {
                    thenRow.setVisibility(View.GONE);
                }
            }
            if (route.dueAnnouncement(ANNOUNCE_M)) announce(b, toTurn);
        }
        int rs = route.remainingS();
        etaTime.setText(NavRoute.formatDuration(rs));
        String clock = DateFormat.getTimeFormat(act).format(new Date(System.currentTimeMillis() + rs * 1000L));
        etaSub.setText(NavRoute.formatDistance(route.remainingM(), locale) + "  ·  " + act.getString(R.string.nav_arrival_at, clock));
        if (stepChanged && stepAdapter != null) stepAdapter.notifyDataSetChanged();
        updateDots();
    }

    private void announce(int b, double toTurn) {
        String text;
        if (b < 0) {
            text = act.getString(R.string.nav_arrive_step);
        } else {
            String ins = route.steps.get(b).instruction;
            text = (b == 0 || toTurn < 15) ? ins
                    : act.getString(R.string.nav_in, NavRoute.formatDistance(toTurn, locale), ins);
        }
        if (host.isSpeechOn()) host.speak(text.replace("/", " "));
        if (b != 0 && host.isVibrationOn()) host.vibrate();
    }

    private void showArrived() {
        if (arrivedHandled) return;
        arrivedHandled = true;
        turnIcon.setImageResource(R.drawable.nav_arrive);
        turnDistance.setTextSize(24);
        turnDistance.setText(R.string.nav_arrived);
        turnText.setText(destTitle);
        turnDetail.setVisibility(View.GONE);
        thenRow.setVisibility(View.GONE);
        rerouteBtn.setVisibility(View.GONE);
        etaTime.setText(R.string.nav_arrived);
        etaSub.setText(destTitle);
        if (host.isSpeechOn()) host.speak(act.getString(R.string.nav_arrived));
        if (host.isVibrationOn()) host.vibrate();
        host.logEvent("Navigation_Arrived");
        host.onArrived();
    }

    private void updateMuteIcon(boolean on) {
        muteBtn.setImageResource(on ? R.drawable.nav_volume_on : R.drawable.nav_volume_off);
    }

    private void toggleSteps() {
        if (route == null) return;
        if (stepList.getVisibility() == View.VISIBLE) {
            stepList.setVisibility(View.GONE);
        } else {
            ViewGroup.LayoutParams lp = stepList.getLayoutParams();
            int rows = route.steps.size() + 1;
            int max = (int) (act.getResources().getDisplayMetrics().heightPixels * 0.42);
            lp.height = Math.min(max, rows * dp(64));
            stepList.setLayoutParams(lp);
            stepList.setVisibility(View.VISIBLE);
            if (stepAdapter != null) stepAdapter.notifyDataSetChanged();
            int b = route.bannerStep();
            stepList.setSelection(Math.max(0, b < 0 ? route.steps.size() - 1 : b - 1));
        }
        updatePadding();
    }

    private void showStepOnMap(int pos) {
        if (route == null) return;
        double[] p = pos >= route.steps.size() ? route.steps.get(route.steps.size() - 1).end()
                : route.steps.get(pos).start();
        host.stopFollow();
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(p[0], p[1]), 18.5f));
    }

    private void overview() {
        if (route == null) return;
        List<double[]> pts = mode == Mode.ACTIVE ? route.remainingPoints() : route.allPoints();
        if (pts.isEmpty()) return;
        LatLngBounds.Builder bb = new LatLngBounds.Builder();
        for (double[] p : pts) bb.include(new LatLng(p[0], p[1]));
        host.stopFollow();
        // camera padding is on top of the map padding (turn card + panel)
        try {
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(bb.build(), dp(48)));
        } catch (Exception e) {
            double[] p = pts.get(0);
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(p[0], p[1]), 17f));
        }
    }

    /** Keep the Google logo, camera centre and controls clear of our cards. */
    private void updatePadding() {
        int top = turnCard.getVisibility() == View.VISIBLE ? turnCard.getBottom() : 0;
        int bottom = panel.getVisibility() == View.VISIBLE ? panel.getHeight() : 0;
        if (mode == Mode.NONE) {
            top = 0;
            bottom = 0;
        }
        map.setPadding(0, top, 0, bottom);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) controls.getLayoutParams();
        int want = (bottom > 0 ? bottom : navBarInset) + dp(8);   // + 6 dp padding inside = 14 dp
        if (lp.bottomMargin != want) {
            lp.bottomMargin = want;
            controls.setLayoutParams(lp);
        }
    }

    // ---------------- map drawing ----------------

    private void drawRoute() {
        float w = 7 * density;
        remainingCasing = map.addPolyline(new PolylineOptions().width(w + 4 * density).color(ROUTE_CASING)
                .startCap(new RoundCap()).endCap(new RoundCap()).jointType(JointType.ROUND).zIndex(1));
        remainingLine = map.addPolyline(new PolylineOptions().width(w).color(ROUTE_BLUE)
                .startCap(new RoundCap()).endCap(new RoundCap()).jointType(JointType.ROUND).zIndex(2));
        walkedLine = map.addPolyline(new PolylineOptions().width(5 * density).color(WALKED_GREY)
                .pattern(Arrays.asList(new Dot(), new Gap(6 * density))).jointType(JointType.ROUND).zIndex(1));
        for (int i = 1; i < route.steps.size(); i++) {
            double[] p = route.steps.get(i).start();
            turnDots.add(map.addMarker(new MarkerOptions().position(new LatLng(p[0], p[1]))
                    .icon(dotIcon).anchor(0.5f, 0.5f).flat(true).zIndex(3)));
        }
        dotNext = -1;
        updateLines();
    }

    private void updateLines() {
        if (route == null || remainingLine == null) return;
        List<LatLng> rem = toLatLng(route.remainingPoints());
        remainingLine.setPoints(rem);
        remainingCasing.setPoints(rem);
        walkedLine.setPoints(toLatLng(route.walkedPoints()));
    }

    private void updateDots() {
        if (route == null) return;
        int b = mode == Mode.ACTIVE ? route.bannerStep() : -1;
        if (b == dotNext) return;
        for (int i = 0; i < turnDots.size(); i++) {
            Marker m = turnDots.get(i);
            int stepIdx = i + 1;
            m.setVisible(stepIdx >= route.currentStep() + 1 || stepIdx == b);
            m.setIcon(stepIdx == b ? dotIconNext : dotIcon);
            m.setZIndex(stepIdx == b ? 4 : 3);
        }
        dotNext = b;
    }

    private void clearMapObjects() {
        if (remainingLine != null) remainingLine.remove();
        if (remainingCasing != null) remainingCasing.remove();
        if (walkedLine != null) walkedLine.remove();
        remainingLine = remainingCasing = walkedLine = null;
        for (Marker m : turnDots) m.remove();
        turnDots.clear();
        dotNext = -1;
    }

    private static List<LatLng> toLatLng(List<double[]> pts) {
        List<LatLng> out = new ArrayList<>(pts.size());
        for (double[] p : pts) out.add(new LatLng(p[0], p[1]));
        return out;
    }

    private Bitmap dot(int fill, int ring, int sizeDp) {
        int s = dp(sizeDp);
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(ring);
        c.drawCircle(s / 2f, s / 2f, s / 2f, p);
        p.setColor(fill);
        c.drawCircle(s / 2f, s / 2f, s / 2f - dp(3), p);
        return bmp;
    }

    private int dp(int v) {
        return (int) (v * density + 0.5f);
    }

    // ---------------- icons ----------------

    public static int iconFor(String maneuver, String instruction) {
        String m = maneuver == null ? "" : maneuver;
        switch (m) {
            case "turn-left": return R.drawable.nav_turn_left;
            case "turn-right": return R.drawable.nav_turn_right;
            case "turn-slight-left":
            case "keep-left":
            case "fork-left":
            case "ramp-left": return R.drawable.nav_slight_left;
            case "turn-slight-right":
            case "keep-right":
            case "fork-right":
            case "ramp-right": return R.drawable.nav_slight_right;
            case "turn-sharp-left": return R.drawable.nav_sharp_left;
            case "turn-sharp-right": return R.drawable.nav_sharp_right;
            case "uturn-left": return R.drawable.nav_uturn_left;
            case "uturn-right": return R.drawable.nav_uturn_right;
            case "roundabout-left":
            case "roundabout-right": return R.drawable.nav_roundabout;
            default: return R.drawable.nav_straight;
        }
    }

    // ---------------- step list ----------------

    private class StepAdapter extends ArrayAdapter<Integer> {
        StepAdapter() {
            super(act, 0);
            for (int i = 0; i <= route.steps.size(); i++) add(i);
        }

        @Override
        public View getView(int pos, View v, ViewGroup parent) {
            if (v == null) v = LayoutInflater.from(act).inflate(R.layout.nav_step_row, parent, false);
            ImageView icon = v.findViewById(R.id.stepIcon);
            View tile = v.findViewById(R.id.stepTile);
            TextView text = v.findViewById(R.id.stepText);
            TextView detail = v.findViewById(R.id.stepDetail);
            TextView dist = v.findViewById(R.id.stepDistance);
            int b = route == null ? 0 : route.bannerStep();
            boolean last = route == null || pos >= route.steps.size();
            boolean isNext = mode == Mode.ACTIVE && (last ? b < 0 : pos == b);
            boolean done = mode == Mode.ACTIVE && !last && route != null && pos < b;
            if (last) {
                icon.setImageResource(R.drawable.nav_arrive);
                text.setText(destTitle);
                detail.setText(R.string.nav_arrive_step);
                detail.setVisibility(View.VISIBLE);
                dist.setText("");
            } else {
                NavRoute.Step s = route.steps.get(pos);
                icon.setImageResource(pos == 0 ? R.drawable.nav_straight : iconFor(s.maneuver, s.instruction));
                text.setText(s.instruction);
                detail.setText(s.detail);
                detail.setVisibility(s.detail.isEmpty() ? View.GONE : View.VISIBLE);
                dist.setText(NavRoute.formatDistance(s.lengthM, locale));
            }
            icon.setColorFilter(isNext ? Color.WHITE : act.getResources().getColor(R.color.nav_text));
            tile.setBackgroundResource(isNext ? R.drawable.nav_step_tile_on : R.drawable.nav_step_tile);
            v.setBackgroundColor(isNext ? act.getResources().getColor(R.color.nav_step_bg_on) : Color.WHITE);
            v.setAlpha(done ? 0.45f : 1f);
            return v;
        }
    }
}
