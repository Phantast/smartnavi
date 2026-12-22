package com.ilm.sandwich.tools;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Destination search that lists the places CLOSEST to the user first.
 * <p>
 * Google's Autocomplete only returns 5 suggestions and does not sort them by
 * distance, so a nearby shop is often missing (typing "Sainsburys" showed stores
 * in Coventry and Manchester). We therefore combine two sources:
 * <ol>
 *   <li>Places Nearby Search with rankby=distance and the typed text as keyword:
 *   real places sorted by distance (also finds typos like "Sainbsurys").</li>
 *   <li>Places Autocomplete predictions (addresses, streets, towns), used after
 *   the nearby places, also sorted by distance.</li>
 * </ol>
 * The ranking logic here is plain Java so it can be unit tested.
 */
public class PlaceSearch {

    public static final String NEARBY_URL = "https://maps.googleapis.com/maps/api/place/nearbysearch/json";
    public static final int MAX_NEARBY = 6;
    public static final int MAX_TOTAL = 10;

    /** One row in the search list. */
    public static class Result {
        public final String placeId;
        public final String name;
        public final String address;
        /** Only known for nearby results; predictions need a place lookup. */
        public final boolean hasLatLng;
        public final double lat;
        public final double lng;
        public final List<String> types;
        /** Distance from the user in metres, or -1 if unknown. */
        public final double distanceMeters;

        public Result(String placeId, String name, String address, boolean hasLatLng,
                      double lat, double lng, List<String> types, double distanceMeters) {
            this.placeId = placeId;
            this.name = name;
            this.address = address;
            this.hasLatLng = hasLatLng;
            this.lat = lat;
            this.lng = lng;
            this.types = types == null ? Collections.<String>emptyList() : types;
            this.distanceMeters = distanceMeters;
        }

        /** Prediction from Autocomplete (no coordinates yet). */
        public static Result prediction(String placeId, String name, String address, Integer distanceMeters) {
            return new Result(placeId, name, address, false, 0, 0, null,
                    distanceMeters == null ? -1 : distanceMeters);
        }

        @Override
        public String toString() {
            return name + " | " + address + " | " + Math.round(distanceMeters) + " m";
        }
    }

    /** Parse a Nearby Search JSON reply. Returns an empty list on any error. */
    public static List<Result> parseNearby(String json, double userLat, double userLng) {
        List<Result> out = new ArrayList<>();
        if (json == null) return out;
        try {
            JSONObject root = new JSONObject(json);
            JSONArray results = root.optJSONArray("results");
            if (results == null) return out;
            for (int i = 0; i < results.length(); i++) {
                JSONObject r = results.optJSONObject(i);
                if (r == null) continue;
                JSONObject loc = r.optJSONObject("geometry") == null ? null
                        : r.optJSONObject("geometry").optJSONObject("location");
                if (loc == null) continue;
                if ("CLOSED_PERMANENTLY".equals(r.optString("business_status"))) continue;
                double lat = loc.optDouble("lat");
                double lng = loc.optDouble("lng");
                List<String> types = new ArrayList<>();
                JSONArray t = r.optJSONArray("types");
                if (t != null) for (int k = 0; k < t.length(); k++) types.add(t.optString(k));
                out.add(new Result(r.optString("place_id"), r.optString("name"),
                        r.optString("vicinity"), true, lat, lng, types,
                        distanceMeters(userLat, userLng, lat, lng)));
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return out;
    }

    /**
     * Build the list shown to the user: nearby places first (closest first),
     * then Autocomplete predictions (closest first, unknown distance last).
     * Cash machines are left out unless the user asks for one, so "Sainsburys"
     * shows the shop and not the ATM outside it.
     */
    public static List<Result> rank(String query, List<Result> nearby, List<Result> predictions) {
        boolean wantsAtm = wantsCashMachine(query);
        Set<String> seen = new HashSet<>();
        List<Result> near = new ArrayList<>();
        if (nearby != null) {
            for (Result r : nearby) {
                if (!wantsAtm && r.types.contains("atm")) continue;
                if (r.placeId != null && !r.placeId.isEmpty() && !seen.add(r.placeId)) continue;
                near.add(r);
            }
        }
        sortByDistance(near);
        if (near.size() > MAX_NEARBY) near = new ArrayList<>(near.subList(0, MAX_NEARBY));

        List<Result> pred = new ArrayList<>();
        if (predictions != null) {
            for (Result r : predictions) {
                if (r.placeId != null && !r.placeId.isEmpty() && !seen.add(r.placeId)) continue;
                pred.add(r);
            }
        }
        sortByDistance(pred);

        List<Result> out = new ArrayList<>(near);
        out.addAll(pred);
        if (out.size() > MAX_TOTAL) out = new ArrayList<>(out.subList(0, MAX_TOTAL));
        return out;
    }

    static boolean wantsCashMachine(String query) {
        if (query == null) return false;
        String q = query.toLowerCase(Locale.ROOT);
        return q.contains("atm") || q.contains("cash") || q.contains("bank")
                || q.contains("geldautomat") || q.contains("bankomat");
    }

    /** Stable sort, unknown distances (-1) go last. */
    static void sortByDistance(List<Result> list) {
        Collections.sort(list, (a, b) -> {
            boolean au = a.distanceMeters < 0, bu = b.distanceMeters < 0;
            if (au != bu) return au ? 1 : -1;
            return Double.compare(a.distanceMeters, b.distanceMeters);
        });
    }

    /** Great-circle distance in metres. */
    public static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }

    /** Short distance text for the list, e.g. "250 m" or "3.4 km". */
    public static String formatDistance(double meters) {
        if (meters < 0) return "";
        if (meters < 1000) return Math.round(meters) + " m";
        return String.format(Locale.ROOT, "%.1f km", meters / 1000.0);
    }

    /**
     * Nearby Search request (call from a background thread). The Maps key is
     * restricted to this Android app, so the app's package name and signing
     * certificate SHA-1 are sent as headers, as the Google SDKs do.
     */
    public static String fetchNearby(String query, double lat, double lng, String key,
                                     String packageName, String certSha1, String language) {
        HttpRequests http = new HttpRequests();
        http.setURL(NEARBY_URL);
        http.setMethod("GET");
        http.addValue("location", lat + "," + lng);
        http.addValue("rankby", "distance");
        http.addValue("keyword", query);
        http.addValue("language", language);
        http.addValue("key", key);
        if (packageName != null) http.addRequestHeader("X-Android-Package", packageName);
        if (certSha1 != null) http.addRequestHeader("X-Android-Cert", certSha1);
        return http.doRequest();
    }
}
