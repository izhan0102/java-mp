package com.dihadi.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class Worker {
    private final String id;
    private String name;
    private final String phone;
    private final List<Skill> skills = new ArrayList<>();
    private Area area;
    private double lat;
    private double lng;
    private int yearsExperience;
    private String language;
    private boolean availableToday;
    private boolean smartphone;
    private boolean verified;
    private int travelRadiusKm = 8;
    private LocalDate joined;
    private long walletBalance;
    private double ratingSum;
    private int ratingCount;
    private int hiredCount;
    private int completedCount;
    private final Map<Skill, Integer> endorsements = new EnumMap<>(Skill.class);

    public Worker(String id, String name, String phone) {
        this.id = id;
        this.name = name;
        this.phone = phone;
    }

    public Skill primarySkill() { return skills.isEmpty() ? Skill.HELPER : skills.get(0); }

    public double getRating() {
        return ratingCount == 0 ? 0 : Math.round(ratingSum / ratingCount * 10) / 10.0;
    }

    /** Share of hired jobs the worker actually turned up for and completed. */
    public int getReliability() {
        return hiredCount == 0 ? 100 : (int) Math.round(100.0 * completedCount / hiredCount);
    }

    public void addRating(int stars) { ratingSum += stars; ratingCount++; }
    public void endorse(Skill s) { endorsements.merge(s, 1, Integer::sum); }
    public void credit(long amount) { walletBalance += amount; }
    public void debit(long amount) { walletBalance -= amount; }
    public void incHired() { hiredCount++; }
    public void incCompleted() { completedCount++; }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public List<Skill> getSkills() { return skills; }
    public Area getArea() { return area; }
    public void setArea(Area area) { this.area = area; }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    public void setLocation(double lat, double lng) { this.lat = lat; this.lng = lng; }
    public int getYearsExperience() { return yearsExperience; }
    public void setYearsExperience(int y) { this.yearsExperience = y; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public boolean isAvailableToday() { return availableToday; }
    public void setAvailableToday(boolean a) { this.availableToday = a; }
    public boolean isSmartphone() { return smartphone; }
    public void setSmartphone(boolean s) { this.smartphone = s; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean v) { this.verified = v; }
    public int getTravelRadiusKm() { return travelRadiusKm; }
    public void setTravelRadiusKm(int r) { this.travelRadiusKm = r; }
    public LocalDate getJoined() { return joined; }
    public void setJoined(LocalDate joined) { this.joined = joined; }
    public long getWalletBalance() { return walletBalance; }
    public int getRatingCount() { return ratingCount; }
    public int getHiredCount() { return hiredCount; }
    public int getCompletedCount() { return completedCount; }
    public Map<Skill, Integer> getEndorsements() { return endorsements; }
}
