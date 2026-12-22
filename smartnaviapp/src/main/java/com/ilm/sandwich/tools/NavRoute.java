package com.ilm.sandwich.tools;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A walking route split into steps, plus the live progress along it (SmartNavi 2.6).
 * Pure Java (no Android classes) so it can be unit tested.
 *
 * Google step i describes the manoeuvre at the START of step i ("Turn left onto X"),
 * so while the user walks along step i the next manoeuvre is step i+1.
 */
public class NavRoute {

    /** Off the route when further than this from every remaining step (metres). */
    static final double OFF_ROUTE_M = 45;
    /** Arrived when this close to the destination (metres). */
    static final double ARRIVE_M = 15;
    /** How many steps ahead we may jump at once (skipped short steps). */
    static final int LOOK_AHEAD = 3;

    public static class Step {
        public final String instruction;   // plain text, main line
        public final String detail;        // plain text extra line ("Destination will be on the right"), may be ""
        public final String maneuver;      // Google maneuver id or "" (straight)
        public final double lengthM;
        public final int durationS;
        public final List<double[]> points; // lat, lng
        final double[] cum;                 // cumulative distance at each point

        public Step(String instruction, String detail, String maneuver, int durationS, List<double[]> points) {
            this.instruction = instruction;
            this.detail = detail == null ? "" : detail;
            this.maneuver = maneuver == null ? "" : maneuver;
            this.durationS = durationS;
            this.points = points;
            this.cum = new double[points.size()];
            double sum = 0;
            for (int k = 1; k < points.size(); k++) {
                sum += dist(points.get(k - 1), points.get(k));
                cum[k] = sum;
            }
            this.lengthM = sum;
        }

        public double[] end() {
            return points.get(points.size() - 1);
        }

        public double[] start() {
            return points.get(0);
        }
    }

    /** Result of projecting a position onto a step. */
    static class Proj {
        double offM;   // distance from the line
        double alongM; // distance along the step from its start
    }

    public final List<Step> steps;
    public final double totalM;
    public final int totalS;

    // live progress
    private int current = 0;
    private double alongCurrent = 0;
    private double offM = 0;
    private boolean arrived = false;
    private boolean started = false;
    private int announcedFor = -1;

    public NavRoute(List<Step> steps) {
        this.steps = Collections.unmodifiableList(steps);
        double m = 0;
        int s = 0;
        for (Step st : steps) {
            m += st.lengthM;
            s += st.durationS;
        }
        totalM = m;
        totalS = s;
    }

    /** Parse the "steps" array of a Google Directions leg. */
    public static NavRoute fromSteps(JSONArray stepsArray) {
        List<Step> list = new ArrayList<>();
        for (int i = 0; i < stepsArray.length(); i++) {
            JSONObject o = stepsArray.optJSONObject(i);
            if (o == null) continue;
            String html = o.optString("html_instructions", "");
            String[] text = splitInstruction(html);
            String man = o.optString("maneuver", "");
            int dur = 0;
            JSONObject d = o.optJSONObject("duration");
            if (d != null) dur = d.optInt("value", 0);
            List<double[]> pts = null;
            JSONObject poly = o.optJSONObject("polyline");
            if (poly != null) pts = PolylineDecoder.decode(poly.optString("points", ""));
            if (pts == null || pts.isEmpty()) {
                pts = new ArrayList<>();
                JSONObject s = o.optJSONObject("start_location");
                JSONObject e = o.optJSONObject("end_location");
                if (s != null) pts.add(new double[]{s.optDouble("lat"), s.optDouble("lng")});
                if (e != null) pts.add(new double[]{e.optDouble("lat"), e.optDouble("lng")});
            }
            if (pts.isEmpty()) continue;
            if (pts.size() == 1) pts.add(pts.get(0));
            list.add(new Step(text[0], text[1], man, dur, pts));
        }
        return new NavRoute(list);
    }

    /** Google html_instructions -> {main line, extra line}. Extra lines come in &lt;div&gt; blocks. */
    static String[] splitInstruction(String html) {
        if (html == null) return new String[]{"", ""};
        String main = html;
        String detail = "";
        int div = html.indexOf("<div");
        if (div >= 0) {
            main = html.substring(0, div);
            detail = html.substring(div);
        }
        return new String[]{clean(main), clean(detail)};
    }

    static String clean(String s) {
        String t = s.replaceAll("</div>\\s*<div[^>]*>", ". ")
                .replaceAll("<[^>]+>", "")
                .replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")
                .replaceAll("\\s+", " ").trim();
        return t;
    }

    // ---------- progress ----------

    /**
     * Feed a new position. Returns true when the current step changed.
     */
    public boolean update(double lat, double lng) {
        if (steps.isEmpty() || arrived) return false;
        double[] p = {lat, lng};
        int old = current;
        int best = -1;
        double bestOff = Double.MAX_VALUE;
        Proj bestProj = null;
        int last = Math.min(steps.size() - 1, current + LOOK_AHEAD);
        for (int j = current; j <= last; j++) {
            Proj pr = project(steps.get(j), p);
            // small bias for the current step so we don't flicker at a corner
            double score = pr.offM - (j == current ? 3 : 0);
            if (score < bestOff) {
                bestOff = score;
                best = j;
                bestProj = pr;
            }
        }
        Proj curProj = project(steps.get(current), p);
        // advance when the end of the current step is reached
        Step cur = steps.get(current);
        if (best == current && current < steps.size() - 1 && cur.lengthM - curProj.alongM < 8
                && dist(p, cur.end()) < 20) {
            best = current + 1;
            bestProj = project(steps.get(best), p);
        }
        if (bestProj != null && bestProj.offM < OFF_ROUTE_M) {
            current = best;
            alongCurrent = bestProj.alongM;
            offM = bestProj.offM;
        } else {
            // off route: keep the step, remember how far off we are
            alongCurrent = curProj.alongM;
            offM = Math.min(curProj.offM, bestProj == null ? curProj.offM : bestProj.offM);
        }
        if (alongCurrent > 10 || current > 0) started = true;
        if (dist(p, steps.get(steps.size() - 1).end()) < ARRIVE_M
                || (current == steps.size() - 1 && distToManeuverM() < 8 && offM < OFF_ROUTE_M)) {
            arrived = true;
        }
        return current != old;
    }

    public int currentStep() {
        return current;
    }

    public boolean isArrived() {
        return arrived;
    }

    public boolean isOffRoute() {
        return !arrived && offM >= OFF_ROUTE_M;
    }

    /** Index of the step whose instruction the big card shows. -1 = arrival. */
    public int bannerStep() {
        if (!started && current == 0) return 0;  // "Head north on ..." before the first metres
        if (current + 1 < steps.size()) return current + 1;
        return -1;
    }

    /** Distance from the user to the manoeuvre shown on the card (metres). */
    public double distToManeuverM() {
        if (steps.isEmpty()) return 0;
        if (!started && current == 0) return steps.get(0).lengthM - alongCurrent;
        return Math.max(0, steps.get(current).lengthM - alongCurrent);
    }

    public double remainingM() {
        if (steps.isEmpty()) return 0;
        double r = Math.max(0, steps.get(current).lengthM - alongCurrent);
        for (int j = current + 1; j < steps.size(); j++) r += steps.get(j).lengthM;
        return r;
    }

    /** Remaining walking time, scaled from Google's own duration for this route. */
    public int remainingS() {
        if (totalM <= 0) return 0;
        double speed = totalS > 0 ? totalM / totalS : 1.3;
        if (speed <= 0.2 || speed > 3) speed = 1.3;
        return (int) Math.round(remainingM() / speed);
    }

    /** True once per step when the voice / vibration prompt for the next manoeuvre is due. */
    public boolean dueAnnouncement(double withinM) {
        int b = bannerStep();
        if (b == announcedFor) return false;
        if (b == 0 || distToManeuverM() <= withinM) {
            announcedFor = b;
            return true;
        }
        return false;
    }

    /** Points of the route the user still has to walk (from the current position on). */
    public List<double[]> remainingPoints() {
        List<double[]> out = new ArrayList<>();
        if (steps.isEmpty()) return out;
        Step cur = steps.get(current);
        out.add(pointAt(cur, alongCurrent));
        for (int k = 0; k < cur.points.size(); k++) {
            if (cur.cum[k] > alongCurrent) out.add(cur.points.get(k));
        }
        for (int j = current + 1; j < steps.size(); j++) {
            List<double[]> pts = steps.get(j).points;
            out.addAll(pts.subList(1, pts.size()));
        }
        return out;
    }

    /** Points of the route already walked. */
    public List<double[]> walkedPoints() {
        List<double[]> out = new ArrayList<>();
        if (steps.isEmpty()) return out;
        for (int j = 0; j < current; j++) {
            List<double[]> pts = steps.get(j).points;
            out.addAll(j == 0 ? pts : pts.subList(1, pts.size()));
        }
        Step cur = steps.get(current);
        for (int k = 0; k < cur.points.size(); k++) {
            if (cur.cum[k] < alongCurrent && !(current > 0 && k == 0)) out.add(cur.points.get(k));
        }
        out.add(pointAt(cur, alongCurrent));
        return out;
    }

    public List<double[]> allPoints() {
        List<double[]> out = new ArrayList<>();
        for (int j = 0; j < steps.size(); j++) {
            List<double[]> pts = steps.get(j).points;
            out.addAll(j == 0 ? pts : pts.subList(1, pts.size()));
        }
        return out;
    }

    // ---------- geometry ----------

    static double[] pointAt(Step s, double along) {
        if (along <= 0) return s.points.get(0);
        for (int k = 1; k < s.points.size(); k++) {
            if (s.cum[k] >= along) {
                double segLen = s.cum[k] - s.cum[k - 1];
                double f = segLen <= 0 ? 0 : (along - s.cum[k - 1]) / segLen;
                double[] a = s.points.get(k - 1), b = s.points.get(k);
                return new double[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f};
            }
        }
        return s.end();
    }

    static Proj project(Step s, double[] p) {
        Proj best = new Proj();
        best.offM = Double.MAX_VALUE;
        double cosLat = Math.cos(Math.toRadians(p[0]));
        for (int k = 1; k < s.points.size(); k++) {
            double[] a = s.points.get(k - 1), b = s.points.get(k);
            // local flat metres around p
            double ax = (a[1] - p[1]) * 111320 * cosLat, ay = (a[0] - p[0]) * 110540;
            double bx = (b[1] - p[1]) * 111320 * cosLat, by = (b[0] - p[0]) * 110540;
            double dx = bx - ax, dy = by - ay;
            double len2 = dx * dx + dy * dy;
            double t = len2 <= 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / len2));
            double cx = ax + t * dx, cy = ay + t * dy;
            double d = Math.sqrt(cx * cx + cy * cy);
            if (d < best.offM) {
                best.offM = d;
                best.alongM = s.cum[k - 1] + t * (s.cum[k] - s.cum[k - 1]);
            }
        }
        if (s.points.size() == 1) {
            best.offM = dist(p, s.points.get(0));
            best.alongM = 0;
        }
        return best;
    }

    /** Haversine distance in metres. */
    public static double dist(double[] a, double[] b) {
        double r = 6371000;
        double dLat = Math.toRadians(b[0] - a[0]);
        double dLng = Math.toRadians(b[1] - a[1]);
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(a[0])) * Math.cos(Math.toRadians(b[0])) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    // ---------- text ----------

    /** Countries that walk in miles/yards (or feet). */
    public static boolean imperial(Locale l) {
        String c = l.getCountry();
        return "US".equals(c) || "GB".equals(c) || "LR".equals(c) || "MM".equals(c);
    }

    /** "80 m", "1.2 km", "120 yd", "0.4 mi", "300 ft". */
    public static String formatDistance(double m, Locale l) {
        if (imperial(l)) {
            double miles = m / 1609.344;
            if (miles >= 0.1) {
                return miles >= 10 ? String.format(Locale.US, "%d mi", Math.round(miles))
                        : String.format(Locale.US, "%.1f mi", miles);
            }
            if ("US".equals(l.getCountry())) {
                long ft = Math.round(m * 3.28084 / 10) * 10;
                return Math.max(10, ft) + " ft";
            }
            long yd = Math.round(m * 1.09361 / 10) * 10;
            if (m * 1.09361 < 50) yd = Math.round(m * 1.09361 / 5) * 5;
            return Math.max(5, yd) + " yd";
        }
        if (m >= 1000) {
            double km = m / 1000;
            String s = km >= 10 ? String.valueOf(Math.round(km)) : String.format(l, "%.1f", km);
            return s + " km";
        }
        long r = m < 100 ? Math.round(m / 5) * 5 : Math.round(m / 10) * 10;
        return Math.max(5, r) + " m";
    }

    /** "4 min", "1 h 05 min". */
    public static String formatDuration(int s) {
        int min = Math.max(1, (int) Math.round(s / 60.0));
        if (min < 60) return min + " min";
        return (min / 60) + " h " + String.format(Locale.US, "%02d", min % 60) + " min";
    }
}
