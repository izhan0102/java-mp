package com.dihadi.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Job {

    public enum Status { OPEN, FILLED, CLOSED }

    private final String id;
    private final String employerId;
    private final Skill skill;
    private final String title;
    private final String description;
    private final Area area;
    private final double lat;
    private final double lng;
    private final int wage;
    private final int days;
    private final int slots;
    private final LocalDate startDate;
    private final String startTime;
    private final boolean urgent;
    private final List<String> perks = new ArrayList<>();
    private final Instant postedAt;
    private int filled;
    private Status status = Status.OPEN;

    public Job(String id, String employerId, Skill skill, String title, String description,
               Area area, double lat, double lng, int wage, int days, int slots,
               LocalDate startDate, String startTime, boolean urgent, Instant postedAt) {
        this.id = id;
        this.employerId = employerId;
        this.skill = skill;
        this.title = title;
        this.description = description;
        this.area = area;
        this.lat = lat;
        this.lng = lng;
        this.wage = wage;
        this.days = days;
        this.slots = slots;
        this.startDate = startDate;
        this.startTime = startTime;
        this.urgent = urgent;
        this.postedAt = postedAt;
    }

    public long totalPay() { return (long) wage * days; }
    public int openSlots() { return Math.max(0, slots - filled); }

    public void incFilled() {
        filled++;
        if (filled >= slots && status == Status.OPEN) status = Status.FILLED;
    }

    public String getId() { return id; }
    public String getEmployerId() { return employerId; }
    public Skill getSkill() { return skill; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Area getArea() { return area; }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    public int getWage() { return wage; }
    public int getDays() { return days; }
    public int getSlots() { return slots; }
    public LocalDate getStartDate() { return startDate; }
    public String getStartTime() { return startTime; }
    public boolean isUrgent() { return urgent; }
    public List<String> getPerks() { return perks; }
    public Instant getPostedAt() { return postedAt; }
    public int getFilled() { return filled; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
}
