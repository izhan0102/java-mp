package com.dihadi.model;

public class Employer {

    public enum Type { HOUSEHOLD, CONTRACTOR, BUSINESS }

    private final String id;
    private final String name;
    private final Type type;
    private final String phone;
    private Area area;
    private double lat;
    private double lng;
    private boolean verified;
    private long walletBalance;
    private double ratingSum;
    private int ratingCount;
    /** Engagements where wages were released by the employer within the promised window. */
    private int onTimeReleases;
    private int totalReleases;
    private long totalPaid;

    public Employer(String id, String name, Type type, String phone) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.phone = phone;
    }

    /** Percentage of payments released on time (no auto-release needed). */
    public int getPayScore() {
        return totalReleases == 0 ? 100 : (int) Math.round(100.0 * onTimeReleases / totalReleases);
    }

    public double getRating() {
        return ratingCount == 0 ? 0 : Math.round(ratingSum / ratingCount * 10) / 10.0;
    }

    public void addRating(int stars) { ratingSum += stars; ratingCount++; }

    public void recordRelease(long amount, boolean onTime) {
        totalReleases++;
        if (onTime) onTimeReleases++;
        totalPaid += amount;
    }

    public void credit(long amount) { walletBalance += amount; }
    public void debit(long amount) { walletBalance -= amount; }

    public String getId() { return id; }
    public String getName() { return name; }
    public Type getType() { return type; }
    public String getPhone() { return phone; }
    public Area getArea() { return area; }
    public void setArea(Area area) { this.area = area; }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    public void setLocation(double lat, double lng) { this.lat = lat; this.lng = lng; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean v) { this.verified = v; }
    public long getWalletBalance() { return walletBalance; }
    public int getRatingCount() { return ratingCount; }
    public int getTotalReleases() { return totalReleases; }
    public long getTotalPaid() { return totalPaid; }
}
