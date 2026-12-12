package com.dihadi.service;

import com.dihadi.model.*;
import com.dihadi.store.DataStore;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/** City-level market intelligence: demand vs supply, wage fairness and payment speed. */
@Service
public class InsightsService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    public record SkillRow(Skill skill, int openSlots, int availableWorkers, int registeredWorkers,
                           int minWage, int avgOffered, String signal) { }

    public record AreaRow(String area, double lat, double lng, int openSlots, int availableWorkers) { }

    private final DataStore store;
    private final WageService wages;

    public InsightsService(DataStore store, WageService wages) {
        this.store = store;
        this.wages = wages;
    }

    public Map<String, Object> stats() {
        synchronized (store) {
            Instant dayStart = LocalDate.now(ZONE).atStartOfDay(ZONE).toInstant();
            long paidToday = 0;
            int paidCountToday = 0;
            long totalPaid = 0;
            for (Engagement g : store.engagements()) {
                if (g.getStatus() != Engagement.Status.PAID) continue;
                totalPaid += g.getAmount();
                if (g.getPaidAt().isAfter(dayStart)) {
                    paidToday += g.getAmount();
                    paidCountToday++;
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("workers", store.workers().size());
            m.put("availableToday", store.workers().stream().filter(Worker::isAvailableToday).count());
            m.put("employers", store.employers().size());
            m.put("openJobs", store.jobs().stream().filter(j -> j.getStatus() == Job.Status.OPEN).count());
            m.put("openSlots", store.jobs().stream().filter(j -> j.getStatus() == Job.Status.OPEN).mapToInt(Job::openSlots).sum());
            m.put("paidToday", paidToday);
            m.put("paymentsToday", paidCountToday);
            m.put("totalPaid", totalPaid);
            m.put("inEscrow", store.engagements().stream().filter(Engagement::isActive).mapToLong(Engagement::getAmount).sum());
            m.put("smsWorkers", store.workers().stream().filter(w -> !w.isSmartphone()).count());
            m.put("blockedBelowMinimum", store.blockedBelowMinimum());
            m.put("sameDayPaidPct", sameDayPaidPct());
            return m;
        }
    }

    public Map<String, Object> insights() {
        synchronized (store) {
            List<SkillRow> skills = new ArrayList<>();
            for (Skill s : Skill.values()) {
                int open = store.jobs().stream().filter(j -> j.getSkill() == s && j.getStatus() == Job.Status.OPEN)
                        .mapToInt(Job::openSlots).sum();
                int avail = (int) store.workers().stream().filter(w -> w.isAvailableToday() && w.getSkills().contains(s)).count();
                int reg = (int) store.workers().stream().filter(w -> w.getSkills().contains(s)).count();
                String signal;
                if (open > avail * 1.3 && open >= 3) signal = "SHORTAGE";
                else if (avail > open * 2 && avail >= 4) signal = "SURPLUS";
                else signal = "BALANCED";
                skills.add(new SkillRow(s, open, avail, reg, s.minWage(), wages.marketAverage(s), signal));
            }
            skills.sort(Comparator.comparingInt(SkillRow::openSlots).reversed());

            List<AreaRow> areas = new ArrayList<>();
            for (Area a : Area.ALL) {
                int open = store.jobs().stream().filter(j -> j.getArea() == a && j.getStatus() == Job.Status.OPEN)
                        .mapToInt(Job::openSlots).sum();
                int avail = (int) store.workers().stream().filter(w -> w.getArea() == a && w.isAvailableToday()).count();
                areas.add(new AreaRow(a.name(), a.lat(), a.lng(), open, avail));
            }

            // Daily wages paid over the last 14 days
            LocalDate today = LocalDate.now(ZONE);
            long[] daily = new long[14];
            for (Engagement g : store.engagements()) {
                if (g.getStatus() != Engagement.Status.PAID) continue;
                long ago = Duration.between(g.getPaidAt().atZone(ZONE).toLocalDate().atStartOfDay(),
                        today.atStartOfDay()).toDays();
                if (ago >= 0 && ago < 14) daily[13 - (int) ago] += g.getAmount();
            }
            List<Map<String, Object>> trend = new ArrayList<>();
            for (int i = 0; i < 14; i++) {
                LocalDate d = today.minusDays(13 - i);
                trend.add(Map.of("date", d.toString(), "label", d.getDayOfMonth() + "", "amount", daily[i]));
            }

            List<Map<String, Object>> slowPayers = store.employers().stream()
                    .filter(e -> e.getTotalReleases() >= 3)
                    .sorted(Comparator.comparingInt(Employer::getPayScore))
                    .limit(5)
                    .map(e -> Map.<String, Object>of("name", MarketplaceService.display(e), "payScore", e.getPayScore(),
                            "jobs", e.getTotalReleases()))
                    .toList();

            Map<String, Object> m = new LinkedHashMap<>(stats());
            m.put("skills", skills);
            m.put("areas", areas);
            m.put("trend", trend);
            m.put("watchlist", slowPayers);
            return m;
        }
    }

    /** Share of paid engagements in the last 30 days where wages arrived on or before the last working day. */
    private int sameDayPaidPct() {
        Instant since = Instant.now().minus(Duration.ofDays(30));
        int total = 0;
        int onTime = 0;
        for (Engagement g : store.engagements()) {
            if (g.getStatus() != Engagement.Status.PAID || g.getPaidAt().isBefore(since)) continue;
            Job j = store.job(g.getJobId()).orElse(null);
            if (j == null) continue;
            total++;
            LocalDate lastDay = j.getStartDate().plusDays(j.getDays() - 1L);
            if (!g.getPaidAt().atZone(ZONE).toLocalDate().isAfter(lastDay)) onTime++;
        }
        return total == 0 ? 100 : (int) Math.round(100.0 * onTime / total);
    }
}
