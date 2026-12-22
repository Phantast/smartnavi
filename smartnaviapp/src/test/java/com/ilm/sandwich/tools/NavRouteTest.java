package com.ilm.sandwich.tools;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.*;

/** SmartNavi 2.6: route steps, progress along the route, distance texts. */
public class NavRouteTest {

    // An L-shaped walk in a city grid: 200 m north, turn right, 150 m east, slight left 50 m.
    private static final double LAT0 = 51.5000, LNG0 = -0.1000;
    private static final double DLAT_PER_M = 1 / 111195.0;
    private static final double DLNG_PER_M = 1 / (111195.0 * Math.cos(Math.toRadians(LAT0)));

    private static double[] at(double northM, double eastM) {
        return new double[]{LAT0 + northM * DLAT_PER_M, LNG0 + eastM * DLNG_PER_M};
    }

    private static NavRoute lRoute() {
        List<NavRoute.Step> s = new ArrayList<>();
        s.add(new NavRoute.Step("Head north on A Road", "", "", 150, Arrays.asList(at(0, 0), at(100, 0), at(200, 0))));
        s.add(new NavRoute.Step("Turn right onto B Street", "", "turn-right", 110, Arrays.asList(at(200, 0), at(200, 150))));
        s.add(new NavRoute.Step("Slight left", "Destination will be on the left", "turn-slight-left", 40,
                Arrays.asList(at(200, 150), at(235, 185))));
        return new NavRoute(s);
    }

    @Test
    public void lengthsAndTotals() {
        NavRoute r = lRoute();
        assertEquals(200, r.steps.get(0).lengthM, 1.5);
        assertEquals(150, r.steps.get(1).lengthM, 1.5);
        assertEquals(399.5, r.totalM, 3);
        assertEquals(300, r.totalS);
    }

    @Test
    public void startShowsHeadInstructionThenNextTurn() {
        NavRoute r = lRoute();
        r.update(at(2, 0)[0], at(2, 0)[1]);
        assertEquals(0, r.bannerStep());
        assertTrue(r.dueAnnouncement(35));      // "Head north" said once
        assertFalse(r.dueAnnouncement(35));
        r.update(at(60, 1)[0], at(60, 1)[1]);
        assertEquals(1, r.bannerStep());        // next: turn right
        assertEquals(140, r.distToManeuverM(), 3);
        assertFalse(r.dueAnnouncement(35));     // still far
        r.update(at(170, -2)[0], at(170, -2)[1]);
        assertTrue(r.dueAnnouncement(35));      // "In 30 m, turn right"
        assertEquals(0, r.currentStep());
    }

    @Test
    public void walkingAroundTheCornerAdvances() {
        NavRoute r = lRoute();
        r.update(at(60, 0)[0], at(60, 0)[1]);
        r.update(at(201, 30)[0], at(201, 30)[1]);
        assertEquals(1, r.currentStep());
        assertEquals(2, r.bannerStep());
        assertEquals(120, r.distToManeuverM(), 3);
        assertEquals(120 + r.steps.get(2).lengthM, r.remainingM(), 4);
    }

    @Test
    public void reachingTheCornerEndAdvancesWithoutTurning() {
        NavRoute r = lRoute();
        r.update(at(60, 0)[0], at(60, 0)[1]);
        r.update(at(197, 0)[0], at(197, 0)[1]);
        assertEquals(1, r.currentStep());
    }

    @Test
    public void neverGoesBack() {
        NavRoute r = lRoute();
        r.update(at(201, 60)[0], at(201, 60)[1]);
        assertEquals(1, r.currentStep());
        r.update(at(150, 0)[0], at(150, 0)[1]);
        assertEquals(1, r.currentStep());
    }

    @Test
    public void offRouteAndBack() {
        NavRoute r = lRoute();
        r.update(at(50, 0)[0], at(50, 0)[1]);
        assertFalse(r.isOffRoute());
        r.update(at(100, -90)[0], at(100, -90)[1]);
        assertTrue(r.isOffRoute());
        r.update(at(110, 3)[0], at(110, 3)[1]);
        assertFalse(r.isOffRoute());
    }

    @Test
    public void arrival() {
        NavRoute r = lRoute();
        r.update(at(201, 60)[0], at(201, 60)[1]);
        r.update(at(215, 165)[0], at(215, 165)[1]);
        assertEquals(2, r.currentStep());
        assertEquals(-1, r.bannerStep());
        assertFalse(r.isArrived());
        r.update(at(230, 180)[0], at(230, 180)[1]);
        assertTrue(r.isArrived());
        assertFalse(r.isOffRoute());
    }

    @Test
    public void walkedPlusRemainingIsTheWholeRoute() {
        NavRoute r = lRoute();
        r.update(at(201, 75)[0], at(201, 75)[1]);
        double walked = len(r.walkedPoints()), rem = len(r.remainingPoints());
        assertEquals(r.totalM, walked + rem, 3);
        assertEquals(275, walked, 4);
    }

    @Test
    public void remainingTimeUsesRouteSpeed() {
        NavRoute r = lRoute();
        r.update(at(201, 75)[0], at(201, 75)[1]);
        double speed = r.totalM / r.totalS;
        assertEquals(r.remainingM() / speed, r.remainingS(), 1.5);
    }

    @Test
    public void parsesGoogleSteps() throws Exception {
        JSONArray a = new JSONArray();
        JSONObject s1 = new JSONObject();
        s1.put("html_instructions", "Head <b>north</b> on <b>Broadway</b> toward <b>Avenue Rd</b>");
        s1.put("duration", new JSONObject().put("value", 60));
        s1.put("polyline", new JSONObject().put("points", "_p~iF~ps|U_ulLnnqC"));
        a.put(s1);
        JSONObject s2 = new JSONObject();
        s2.put("html_instructions", "Turn <b>left</b> onto <b>Avenue Rd</b><div style=\"font-size:0.9em\">Destination will be on the right</div>");
        s2.put("maneuver", "turn-left");
        s2.put("duration", new JSONObject().put("value", 30));
        s2.put("start_location", new JSONObject().put("lat", 40.7).put("lng", -120.95));
        s2.put("end_location", new JSONObject().put("lat", 40.71).put("lng", -120.95));
        a.put(s2);
        NavRoute r = NavRoute.fromSteps(a);
        assertEquals(2, r.steps.size());
        assertEquals("Head north on Broadway toward Avenue Rd", r.steps.get(0).instruction);
        assertEquals("", r.steps.get(0).detail);
        assertEquals("Turn left onto Avenue Rd", r.steps.get(1).instruction);
        assertEquals("Destination will be on the right", r.steps.get(1).detail);
        assertEquals("turn-left", r.steps.get(1).maneuver);
        assertEquals(2, r.steps.get(1).points.size());
        assertEquals(90, r.totalS);
    }

    @Test
    public void moreThanThirtySteps() {
        // the old screen stopped after 30 steps
        List<NavRoute.Step> s = new ArrayList<>();
        for (int i = 0; i < 45; i++) {
            s.add(new NavRoute.Step("Step " + i, "", i == 0 ? "" : "turn-left", 10,
                    Arrays.asList(at(i * 20, 0), at(i * 20 + 20, 0))));
        }
        NavRoute r = new NavRoute(s);
        assertEquals(45, r.steps.size());
        double[] p = at(44 * 20 + 5, 0);
        for (int i = 1; i <= 44; i++) {
            double[] q = at(i * 20 + 5, 0);
            r.update(q[0], q[1]);
        }
        assertEquals(44, r.currentStep());
        assertEquals(p[0], at(44 * 20 + 5, 0)[0], 1e-9);
    }

    @Test
    public void distanceTexts() {
        Locale de = Locale.GERMANY, uk = Locale.UK, us = Locale.US;
        assertEquals("80 m", NavRoute.formatDistance(78, de));
        assertEquals("15 m", NavRoute.formatDistance(14, de));
        assertEquals("340 m", NavRoute.formatDistance(342, de));
        assertEquals("1,2 km", NavRoute.formatDistance(1234, de));
        assertEquals("12 km", NavRoute.formatDistance(12400, de));
        assertEquals("100 yd", NavRoute.formatDistance(91, uk));
        assertEquals("35 yd", NavRoute.formatDistance(32, uk));
        assertEquals("0.5 mi", NavRoute.formatDistance(800, uk));
        assertEquals("300 ft", NavRoute.formatDistance(91, us));
        assertTrue(NavRoute.imperial(uk));
        assertFalse(NavRoute.imperial(Locale.FRANCE));
    }

    @Test
    public void durationTexts() {
        assertEquals("1 min", NavRoute.formatDuration(20));
        assertEquals("5 min", NavRoute.formatDuration(290));
        assertEquals("1 h 05 min", NavRoute.formatDuration(3900));
    }

    private static double len(List<double[]> pts) {
        double d = 0;
        for (int i = 1; i < pts.size(); i++) d += NavRoute.dist(pts.get(i - 1), pts.get(i));
        return d;
    }
}
