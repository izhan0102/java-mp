package com.dihadi.service;

public final class Geo {

    private Geo() { }

    /** Great-circle distance in kilometres (haversine). */
    public static double km(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /**
     * Rough commute estimate for a worker using city buses and walking.
     * Road distance is ~1.4x straight-line; buses average ~16 km/h in traffic, plus a 6-minute wait.
     */
    public static int commuteMinutes(double km) {
        return (int) Math.round(6 + km * 1.4 / 16.0 * 60);
    }

    /** Bus fare estimate (simulated BMTC slabs). */
    public static int busFare(double km) {
        double road = km * 1.4;
        if (road <= 2) return 0;
        if (road <= 4) return 10;
        if (road <= 8) return 15;
        if (road <= 14) return 20;
        if (road <= 20) return 25;
        return 30;
    }

    public static double round1(double v) { return Math.round(v * 10) / 10.0; }
}
