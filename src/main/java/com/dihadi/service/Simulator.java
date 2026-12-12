package com.dihadi.service;

import com.dihadi.model.*;
import com.dihadi.store.DataStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Keeps the simulated city alive: other employers post and hire, other workers
 * apply, check in and get paid. It never acts on behalf of the featured
 * personas, but other people do interact with them (applying to their jobs,
 * sending them offers), so the demo feels like a live marketplace.
 */
@Component
public class Simulator {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    /** Demo value. In production wages auto-release 12 hours after check-in if the employer is silent. */
    private static final Duration AUTO_RELEASE_AFTER = Duration.ofMinutes(30);

    private final DataStore store;
    private final MarketplaceService market;
    private final MatchingEngine matcher;
    private final ActivityFeed feed;
    private final boolean enabled;
    private final Random rnd = new Random();

    public Simulator(DataStore store, MarketplaceService market, MatchingEngine matcher, ActivityFeed feed,
                     @Value("${dihadi.simulator.enabled:true}") boolean enabled) {
        this.store = store;
        this.market = market;
        this.matcher = matcher;
        this.feed = feed;
        this.enabled = enabled;
    }

    @Scheduled(initialDelay = 5000, fixedDelayString = "${dihadi.simulator.interval-ms:3500}")
    public void tick() {
        if (!enabled || store.workers().isEmpty()) return;
        try {
            synchronized (store) {
                housekeeping();
                double r = rnd.nextDouble();
                if (r < .22) postJob();
                else if (r < .50) apply();
                else if (r < .64) hire();
                else if (r < .74) checkIn();
                else if (r < .88) release();
                else if (r < .94) becomeAvailable();
                else if (r < .97) inviteFeatured();
                else blockedPost();
            }
        } catch (RuntimeException ignored) {
            // A simulated actor tried something invalid (e.g. job just filled). Real users get errors; the sim just moves on.
        }
    }

    private void postJob() {
        Employer e = pick(nonFeaturedEmployers());
        Skill s = pick(Skill.values());
        String[] t = pick(DataSeeder.TEMPLATES.get(s));
        int days = rnd.nextDouble() < .6 ? 1 : 2 + rnd.nextInt(4);
        int slots = e.getType() == Employer.Type.HOUSEHOLD ? 1 : 1 + rnd.nextInt(4);
        int wage = (int) Math.round(s.minWage() * (1.0 + rnd.nextDouble() * .35) / 10.0) * 10;
        List<String> perks = new ArrayList<>();
        for (String p : DataSeeder.PERKS) if (rnd.nextDouble() < .2) perks.add(p);
        if (e.getWalletBalance() < (long) wage * days * slots) market.topUp(e.getId(), Math.min(200_000, (long) wage * days * slots + 5000));
        market.postJob(e.getId(), new MarketplaceService.JobRequest(s.name(), t[0], t[1], e.getArea().name(), wage, days,
                slots, rnd.nextDouble() < .7 ? "today" : "tomorrow", String.format("%02d:00", 7 + rnd.nextInt(4)),
                rnd.nextDouble() < .3, perks));
    }

    private void apply() {
        List<Worker> free = store.workers().stream()
                .filter(w -> w.isAvailableToday() && !DataStore.isFeatured(w.getId())).toList();
        if (free.isEmpty()) return;
        Worker w = pick(free);
        Set<String> applied = new HashSet<>();
        for (Engagement g : store.engagements()) if (g.getWorkerId().equals(w.getId())) applied.add(g.getJobId());
        Job best = null;
        int bestScore = -1;
        for (Job j : store.jobs()) {
            if (j.getStatus() != Job.Status.OPEN || applied.contains(j.getId())) continue;
            MatchingEngine.Match m = matcher.jobForWorker(w, j, store.employer(j.getEmployerId()).orElse(null));
            if (m == null) continue;
            int s = m.score() + rnd.nextInt(15);
            if (s > bestScore) { bestScore = s; best = j; }
        }
        if (best != null) market.apply(w.getId(), best.getId(), w.isSmartphone() ? Engagement.Origin.APP : Engagement.Origin.SMS);
    }

    private void hire() {
        List<Engagement> pending = store.engagements().stream()
                .filter(g -> g.getStatus() == Engagement.Status.APPLIED && !DataStore.isFeatured(g.getEmployerId()))
                .toList();
        if (pending.isEmpty()) return;
        Engagement g = pick(pending);
        Employer e = store.employer(g.getEmployerId()).orElseThrow();
        if (e.getWalletBalance() < g.getAmount()) market.topUp(e.getId(), Math.min(200_000, g.getAmount() + 5000));
        market.hire(e.getId(), g.getId());
    }

    private void checkIn() {
        List<Engagement> hired = store.engagements().stream()
                .filter(g -> g.getStatus() == Engagement.Status.HIRED && !DataStore.isFeatured(g.getWorkerId()))
                .toList();
        if (!hired.isEmpty()) {
            Engagement g = pick(hired);
            market.checkIn(g.getWorkerId(), g.getId());
        }
    }

    private void release() {
        List<Engagement> working = store.engagements().stream()
                .filter(g -> g.getStatus() == Engagement.Status.WORKING && !DataStore.isFeatured(g.getEmployerId()))
                .toList();
        if (!working.isEmpty()) {
            Engagement g = pick(working);
            market.release(g.getEmployerId(), g.getId(), rnd.nextDouble() < .7 ? 5 : 4);
        }
    }

    private void becomeAvailable() {
        List<Worker> busy = store.workers().stream()
                .filter(w -> !w.isAvailableToday() && !DataStore.isFeatured(w.getId())).toList();
        if (!busy.isEmpty()) market.setAvailability(pick(busy).getId(), true);
    }

    private void inviteFeatured() {
        Worker w = store.worker(pick(List.of("W101", "W103"))).orElseThrow();
        boolean hasOffer = store.engagements().stream()
                .anyMatch(g -> g.getWorkerId().equals(w.getId()) && g.getStatus() == Engagement.Status.OFFERED);
        if (hasOffer) return;
        for (Job j : store.jobs()) {
            if (j.getStatus() != Job.Status.OPEN || DataStore.isFeatured(j.getEmployerId())) continue;
            if (!w.getSkills().contains(j.getSkill())) continue;
            if (Geo.km(w.getLat(), w.getLng(), j.getLat(), j.getLng()) > 10) continue;
            boolean involved = store.engagements().stream()
                    .anyMatch(g -> g.getJobId().equals(j.getId()) && g.getWorkerId().equals(w.getId()));
            if (involved) continue;
            market.invite(j.getEmployerId(), j.getId(), w.getId());
            return;
        }
    }

    /** Someone tries to post below minimum wage; the Fair Wage Guard blocks it. */
    private void blockedPost() {
        Employer e = pick(nonFeaturedEmployers());
        Skill s = pick(Skill.values());
        int wage = (int) (s.minWage() * .75 / 10) * 10;
        try {
            market.postJob(e.getId(), new MarketplaceService.JobRequest(s.name(), null, null, null, wage, 1, 1,
                    "today", null, false, null));
        } catch (RuntimeException expected) {
            feed.publish("blocked", "⛔", "Blocked a " + s.label() + " post at ₹" + wage + "/day (minimum ₹" + s.minWage() + ")");
        }
    }

    private void housekeeping() {
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(ZONE);
        // Expire stale openings.
        for (Job j : store.jobs()) {
            if (j.getStatus() == Job.Status.OPEN && j.getStartDate().isBefore(today) && !DataStore.isFeatured(j.getEmployerId())) {
                j.setStatus(Job.Status.CLOSED);
            }
        }
        long open = store.jobs().stream().filter(j -> j.getStatus() == Job.Status.OPEN).count();
        if (open > 120) {
            store.jobs().stream()
                    .filter(j -> j.getStatus() == Job.Status.OPEN && !DataStore.isFeatured(j.getEmployerId()))
                    .min(Comparator.comparing(Job::getPostedAt))
                    .ifPresent(j -> market.closeJob(j.getEmployerId(), j.getId()));
        }
        // Auto-release wages employers forgot to confirm.
        for (Engagement g : List.copyOf(store.engagements())) {
            if (g.getStatus() == Engagement.Status.WORKING && g.getCheckInAt() != null
                    && Duration.between(g.getCheckInAt(), now).compareTo(AUTO_RELEASE_AFTER) > 0) {
                market.autoRelease(g.getId());
            }
        }
    }

    private List<Employer> nonFeaturedEmployers() {
        return store.employers().stream().filter(e -> !DataStore.isFeatured(e.getId())).toList();
    }

    private <T> T pick(List<T> list) { return list.get(rnd.nextInt(list.size())); }
    private <T> T pick(T[] arr) { return arr[rnd.nextInt(arr.length)]; }
}
