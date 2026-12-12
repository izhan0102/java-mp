package com.dihadi.service;

import com.dihadi.model.Employer;
import com.dihadi.model.Job;
import com.dihadi.model.Worker;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Explainable two-sided matching. Every score is a sum of named factors so the
 * UI can show the worker (or employer) exactly why a match was suggested.
 */
@Service
public class MatchingEngine {

    public record Factor(String label, int points, int max, String detail) { }

    public record Match(int score, double km, int commuteMinutes, int busFare, long takeHome,
                        List<Factor> factors, List<String> reasons) { }

    /** Scores a job for a worker. Returns null when the job is not a sensible match. */
    public Match jobForWorker(Worker w, Job j, Employer e) {
        int skillPts;
        String skillDetail;
        if (w.primarySkill() == j.getSkill()) {
            skillPts = 35;
            skillDetail = "Your main skill";
        } else if (w.getSkills().contains(j.getSkill())) {
            skillPts = 25;
            skillDetail = "One of your skills";
        } else {
            return null;
        }

        double km = Geo.km(w.getLat(), w.getLng(), j.getLat(), j.getLng());
        double maxKm = w.getTravelRadiusKm() * 1.5;
        if (km > maxKm) return null;
        int distPts = (int) Math.round(25 * Math.pow(Math.max(0, 1 - km / maxKm), 0.8));

        double ratio = (double) j.getWage() / j.getSkill().minWage();
        int wagePts = (int) Math.round(15 * clamp((ratio - 1) / 0.3));
        int pctAbove = (int) Math.round((ratio - 1) * 100);

        int payScore = e == null ? 80 : e.getPayScore();
        int trustPts = (int) Math.round(15 * payScore / 100.0 * (e != null && e.isVerified() ? 1 : 0.85));

        LocalDate today = LocalDate.now();
        int timePts;
        String timeDetail;
        if (j.isUrgent() || j.getStartDate().equals(today)) {
            timePts = 10;
            timeDetail = "Starts today";
        } else if (j.getStartDate().equals(today.plusDays(1))) {
            timePts = 6;
            timeDetail = "Starts tomorrow";
        } else {
            timePts = 3;
            String dow = j.getStartDate().getDayOfWeek().toString();
            timeDetail = "Starts " + dow.charAt(0) + dow.substring(1, 3).toLowerCase();
        }

        int fare = Geo.busFare(km);
        int commute = Geo.commuteMinutes(km);
        long takeHome = (long) (j.getWage() - 2L * fare) * j.getDays();

        List<Factor> factors = List.of(
                new Factor("Skill", skillPts, 35, skillDetail),
                new Factor("Distance", distPts, 25, Geo.round1(km) + " km · ~" + commute + " min"),
                new Factor("Wage", wagePts, 15, pctAbove >= 0 ? pctAbove + "% above minimum" : "Below minimum"),
                new Factor("Employer trust", trustPts, 15, "Pays on time " + payScore + "%"),
                new Factor("Timing", timePts, 10, timeDetail));

        List<String> reasons = new ArrayList<>();
        reasons.add(skillDetail);
        if (km < 1.5) reasons.add("Walking distance");
        else reasons.add("~" + commute + " min away");
        if (pctAbove >= 10) reasons.add("Pays " + pctAbove + "% above minimum");
        if (payScore >= 95) reasons.add("Always pays on time");
        else if (payScore < 80) reasons.add("Slow payer, wage is held in escrow");
        if (!j.getPerks().isEmpty()) reasons.add(String.join(", ", j.getPerks()));

        int score = skillPts + distPts + wagePts + trustPts + timePts;
        return new Match(score, Geo.round1(km), commute, fare, takeHome, factors, reasons);
    }

    /** Scores a worker for an employer's job. Always returns a result; skill mismatch simply scores 0 on that factor. */
    public Match workerForJob(Job j, Worker w) {
        int skillPts = w.primarySkill() == j.getSkill() ? 35 : w.getSkills().contains(j.getSkill()) ? 25 : 0;
        double km = Geo.km(w.getLat(), w.getLng(), j.getLat(), j.getLng());
        int distPts = (int) Math.round(20 * clamp(1 - km / 20));
        double rating = w.getRatingCount() == 0 ? 3.0 : w.getRating();
        int ratingPts = (int) Math.round(15 * rating / 5.0);
        int relPts = (int) Math.round(15 * w.getReliability() / 100.0);
        int expPts = Math.min(10, w.getYearsExperience());
        int availPts = w.isAvailableToday() ? 5 : 0;
        int endorsed = w.getEndorsements().getOrDefault(j.getSkill(), 0);

        List<Factor> factors = List.of(
                new Factor("Skill", skillPts, 35, skillPts == 35 ? "Main skill" : skillPts > 0 ? "Secondary skill" : "Different trade"),
                new Factor("Distance", distPts, 20, Geo.round1(km) + " km away"),
                new Factor("Rating", ratingPts, 15, w.getRatingCount() == 0 ? "New worker" : w.getRating() + "★ from " + w.getRatingCount()),
                new Factor("Reliability", relPts, 15, "Shows up " + w.getReliability() + "%"),
                new Factor("Experience", expPts, 10, w.getYearsExperience() + " yrs"),
                new Factor("Available", availPts, 5, w.isAvailableToday() ? "Free today" : "Not marked free"));

        List<String> reasons = new ArrayList<>();
        if (endorsed > 0) reasons.add(endorsed + " employer endorsements for " + j.getSkill().label());
        if (w.getReliability() >= 95 && w.getHiredCount() >= 5) reasons.add("Never misses work");
        if (km < 3) reasons.add("Lives nearby");
        if (w.isVerified()) reasons.add("ID verified");
        if (!w.isSmartphone()) reasons.add("Uses SMS, replies by text");

        int score = skillPts + distPts + ratingPts + relPts + expPts + availPts;
        int fare = Geo.busFare(km);
        return new Match(score, Geo.round1(km), Geo.commuteMinutes(km), fare,
                (long) (j.getWage() - 2L * fare) * j.getDays(), factors, reasons);
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
