package com.dihadi.service;

import com.dihadi.model.*;
import com.dihadi.store.DataStore;
import com.dihadi.web.ApiException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * The marketplace state machine: posting, applying, hiring, attendance and
 * escrow-backed same-day payment. Every public method locks the store.
 */
@Service
public class MarketplaceService {

    public static final String ESCROW = "ESCROW";

    public record JobRequest(String skill, String title, String description, String area,
                             Integer wage, Integer days, Integer slots, String startDate,
                             String startTime, Boolean urgent, List<String> perks) { }

    private final DataStore store;
    private final WageService wages;
    private final MatchingEngine matcher;
    private final ActivityFeed feed;

    public MarketplaceService(DataStore store, WageService wages, MatchingEngine matcher, ActivityFeed feed) {
        this.store = store;
        this.wages = wages;
        this.matcher = matcher;
        this.feed = feed;
    }

    // ---------------------------------------------------------------- jobs

    public Job postJob(String employerId, JobRequest r) {
        synchronized (store) {
            Employer e = employer(employerId);
            Skill skill = r.skill() == null ? null : Skill.parse(r.skill());
            if (skill == null) throw ApiException.bad("Choose a trade");
            int wage = r.wage() == null ? 0 : r.wage();
            int days = r.days() == null ? 1 : r.days();
            int slots = r.slots() == null ? 1 : r.slots();
            if (days < 1 || days > 30) throw ApiException.bad("Duration must be 1 to 30 days");
            if (slots < 1 || slots > 25) throw ApiException.bad("Workers needed must be 1 to 25");
            WageService.Assessment a = wages.assess(skill, wage);
            if (a.verdict() == WageService.Verdict.BELOW_MINIMUM) {
                store.incBlockedBelowMinimum();
                throw ApiException.bad(a.message());
            }
            Area area = r.area() == null ? e.getArea() : Area.byName(r.area());
            if (area == null) throw ApiException.bad("Unknown area");
            LocalDate start = parseDate(r.startDate());
            String title = blank(r.title()) ? skill.label() + " needed" : r.title().trim();
            if (title.length() > 80) throw ApiException.bad("Title is too long");
            String desc = blank(r.description()) ? "" : r.description().trim();
            if (desc.length() > 400) throw ApiException.bad("Description is too long");

            double lat = area == e.getArea() ? e.getLat() : area.lat();
            double lng = area == e.getArea() ? e.getLng() : area.lng();
            Job j = new Job(store.nextJobId(), e.getId(), skill, title, desc, area, lat, lng, wage, days, slots,
                    start, blank(r.startTime()) ? "09:00" : r.startTime(), Boolean.TRUE.equals(r.urgent()), Instant.now());
            if (r.perks() != null) r.perks().stream().filter(p -> !blank(p)).limit(4).map(String::trim).forEach(j.getPerks()::add);
            store.save(j);
            feed.publish("job", skill.icon(), display(e) + " posted " + slots + " × " + skill.label()
                    + " in " + area.name() + " · ₹" + wage + "/day", e.getId(), j.getId());
            return j;
        }
    }

    public Job closeJob(String employerId, String jobId) {
        synchronized (store) {
            Job j = job(jobId);
            if (!j.getEmployerId().equals(employerId)) throw ApiException.forbidden("Not your job");
            j.setStatus(Job.Status.CLOSED);
            store.engagements().stream()
                    .filter(g -> g.getJobId().equals(j.getId()) && g.isPending())
                    .forEach(g -> g.setStatus(Engagement.Status.REJECTED));
            return j;
        }
    }

    // ---------------------------------------------------------------- worker side

    public Engagement apply(String workerId, String jobId, Engagement.Origin origin) {
        synchronized (store) {
            Worker w = worker(workerId);
            Job j = job(jobId);
            if (j.getStatus() != Job.Status.OPEN) throw ApiException.conflict("This job is no longer open");
            store.engagements().stream()
                    .filter(g -> g.getJobId().equals(j.getId()) && g.getWorkerId().equals(w.getId()))
                    .filter(g -> g.isPending() || g.isActive())
                    .findFirst()
                    .ifPresent(g -> { throw ApiException.conflict("Already " + g.getStatus().name().toLowerCase() + " for this job"); });
            Employer e = employer(j.getEmployerId());
            MatchingEngine.Match m = matcher.workerForJob(j, w);
            Engagement g = new Engagement(store.nextEngagementId(), j.getId(), w.getId(), e.getId(),
                    Engagement.Status.APPLIED, origin, m.score(), Instant.now());
            g.setAmount(j.totalPay());
            store.save(g);
            feed.publish("apply", origin == Engagement.Origin.SMS ? "✉️" : "✋",
                    display(w) + (origin == Engagement.Origin.SMS ? " applied by SMS" : " applied") + " for "
                            + j.getSkill().label() + " work in " + j.getArea().name(), w.getId(), e.getId(), j.getId());
            return g;
        }
    }

    public Engagement accept(String workerId, String engagementId) {
        synchronized (store) {
            Engagement g = engagementFor(workerId, engagementId);
            if (g.getStatus() != Engagement.Status.OFFERED) throw ApiException.conflict("No open offer to accept");
            return doHire(g);
        }
    }

    public Engagement decline(String workerId, String engagementId) {
        synchronized (store) {
            Engagement g = engagementFor(workerId, engagementId);
            if (g.getStatus() == Engagement.Status.OFFERED) g.setStatus(Engagement.Status.DECLINED);
            else if (g.getStatus() == Engagement.Status.APPLIED) g.setStatus(Engagement.Status.WITHDRAWN);
            else throw ApiException.conflict("Cannot cancel at this stage");
            return g;
        }
    }

    public Engagement checkIn(String workerId, String engagementId) {
        synchronized (store) {
            Engagement g = engagementFor(workerId, engagementId);
            if (g.getStatus() != Engagement.Status.HIRED) throw ApiException.conflict("Check-in is only possible after hiring");
            Worker w = worker(workerId);
            Job j = job(g.getJobId());
            g.setStatus(Engagement.Status.WORKING);
            g.setCheckInAt(Instant.now());
            feed.publish("checkin", "📍", display(w) + " checked in at " + j.getArea().name(),
                    w.getId(), g.getEmployerId(), j.getId());
            return g;
        }
    }

    public Worker setAvailability(String workerId, boolean available) {
        synchronized (store) {
            Worker w = worker(workerId);
            w.setAvailableToday(available);
            if (available) feed.publish("available", "🟢", display(w) + " (" + w.primarySkill().label()
                    + ") is free for work today in " + w.getArea().name(), w.getId());
            return w;
        }
    }

    public Txn withdraw(String workerId, long amount, String upi) {
        synchronized (store) {
            Worker w = worker(workerId);
            if (amount <= 0) throw ApiException.bad("Enter an amount");
            if (amount > w.getWalletBalance()) throw ApiException.bad("Not enough balance");
            w.debit(amount);
            Txn t = new Txn(store.nextTxnId(), Txn.Type.WITHDRAWAL, w.getId(), -amount,
                    "Sent to " + (blank(upi) ? w.getPhone() + "@upi" : upi.trim()), null, Instant.now());
            store.record(t);
            return t;
        }
    }

    // ---------------------------------------------------------------- employer side

    public Engagement invite(String employerId, String jobId, String workerId) {
        synchronized (store) {
            Job j = job(jobId);
            if (!j.getEmployerId().equals(employerId)) throw ApiException.forbidden("Not your job");
            if (j.getStatus() != Job.Status.OPEN) throw ApiException.conflict("Job is not open");
            Worker w = worker(workerId);
            boolean exists = store.engagements().stream().anyMatch(g -> g.getJobId().equals(j.getId())
                    && g.getWorkerId().equals(w.getId()) && (g.isPending() || g.isActive()));
            if (exists) throw ApiException.conflict(display(w) + " is already on this job");
            Engagement g = new Engagement(store.nextEngagementId(), j.getId(), w.getId(), employerId,
                    Engagement.Status.OFFERED, Engagement.Origin.INVITE, matcher.workerForJob(j, w).score(), Instant.now());
            g.setAmount(j.totalPay());
            store.save(g);
            if (!w.isSmartphone()) {
                store.smsThread(w.getPhone()).add(new SmsMessage(false, "DIHADI: Job offer " + j.getSkill().label() + ", "
                        + j.getArea().name() + ", Rs" + j.getWage() + "/day x" + j.getDays() + ". Reply HAAN " + g.getId()
                        + " to accept.", Instant.now()));
            }
            feed.publish("invite", "📨", display(employer(employerId)) + " invited " + display(w)
                    + " for " + j.getSkill().label() + " work", w.getId(), employerId, j.getId());
            return g;
        }
    }

    public Engagement hire(String employerId, String engagementId) {
        synchronized (store) {
            Engagement g = engagement(engagementId);
            if (!g.getEmployerId().equals(employerId)) throw ApiException.forbidden("Not your job");
            if (g.getStatus() != Engagement.Status.APPLIED) throw ApiException.conflict("Only applicants can be hired");
            return doHire(g);
        }
    }

    public Engagement reject(String employerId, String engagementId) {
        synchronized (store) {
            Engagement g = engagement(engagementId);
            if (!g.getEmployerId().equals(employerId)) throw ApiException.forbidden("Not your job");
            if (!g.isPending()) throw ApiException.conflict("Cannot reject at this stage");
            g.setStatus(Engagement.Status.REJECTED);
            return g;
        }
    }

    /** Employer confirms the work is done; escrow is released to the worker instantly. */
    public Engagement release(String employerId, String engagementId, Integer stars) {
        synchronized (store) {
            Engagement g = engagement(engagementId);
            if (!g.getEmployerId().equals(employerId)) throw ApiException.forbidden("Not your job");
            if (!g.isActive()) throw ApiException.conflict("Nothing to release");
            doRelease(g, false);
            if (stars != null) rateWorker(g, stars);
            return g;
        }
    }

    /** Releases wages the employer forgot to confirm. Counts against the employer's pay score. */
    public Engagement autoRelease(String engagementId) {
        synchronized (store) {
            Engagement g = engagement(engagementId);
            if (g.getStatus() != Engagement.Status.WORKING) return g;
            doRelease(g, true);
            return g;
        }
    }

    public Engagement noShow(String employerId, String engagementId) {
        synchronized (store) {
            Engagement g = engagement(engagementId);
            if (!g.getEmployerId().equals(employerId)) throw ApiException.forbidden("Not your job");
            if (g.getStatus() != Engagement.Status.HIRED) throw ApiException.conflict("Only hired workers who have not checked in can be marked absent");
            Employer e = employer(employerId);
            g.setStatus(Engagement.Status.NO_SHOW);
            e.credit(g.getAmount());
            store.record(new Txn(store.nextTxnId(), Txn.Type.ESCROW_RELEASE, e.getId(), g.getAmount(), "Refund: worker absent", g.getId(), Instant.now()));
            Job j = job(g.getJobId());
            if (j.getStatus() == Job.Status.FILLED) j.setStatus(Job.Status.OPEN);
            return g;
        }
    }

    public Txn topUp(String employerId, long amount) {
        synchronized (store) {
            Employer e = employer(employerId);
            if (amount < 100 || amount > 200000) throw ApiException.bad("Top up between ₹100 and ₹2,00,000");
            e.credit(amount);
            Txn t = new Txn(store.nextTxnId(), Txn.Type.TOPUP, e.getId(), amount, "Added via UPI", null, Instant.now());
            store.record(t);
            return t;
        }
    }

    public Engagement rate(String actorId, String engagementId, int stars) {
        synchronized (store) {
            Engagement g = engagement(engagementId);
            if (g.getStatus() != Engagement.Status.PAID) throw ApiException.conflict("You can rate after payment");
            if (g.getEmployerId().equals(actorId)) {
                if (g.getRatingByEmployer() != null) throw ApiException.conflict("Already rated");
                rateWorker(g, stars);
            } else if (g.getWorkerId().equals(actorId)) {
                if (g.getRatingByWorker() != null) throw ApiException.conflict("Already rated");
                checkStars(stars);
                g.setRatingByWorker(stars);
                employer(g.getEmployerId()).addRating(stars);
            } else {
                throw ApiException.forbidden("Not part of this job");
            }
            return g;
        }
    }

    // ---------------------------------------------------------------- internals

    private Engagement doHire(Engagement g) {
        Job j = job(g.getJobId());
        if (j.getStatus() != Job.Status.OPEN || j.openSlots() == 0) throw ApiException.conflict("All positions are filled");
        Employer e = employer(g.getEmployerId());
        Worker w = worker(g.getWorkerId());
        long amount = j.totalPay();
        if (e.getWalletBalance() < amount) {
            throw ApiException.conflict("Add ₹" + String.format("%,d", amount - e.getWalletBalance())
                    + " to your wallet. Wages are locked in escrow before the worker travels.");
        }
        e.debit(amount);
        store.record(new Txn(store.nextTxnId(), Txn.Type.ESCROW_LOCK, e.getId(), -amount,
                "Locked for " + display(w), g.getId(), Instant.now()));
        g.setAmount(amount);
        g.setStatus(Engagement.Status.HIRED);
        g.setHiredAt(Instant.now());
        w.incHired();
        j.incFilled();
        if (j.getStatus() == Job.Status.FILLED) {
            store.engagements().stream()
                    .filter(o -> o.getJobId().equals(j.getId()) && o.isPending())
                    .forEach(o -> o.setStatus(Engagement.Status.REJECTED));
        }
        if (!w.isSmartphone()) {
            store.smsThread(w.getPhone()).add(new SmsMessage(false, "DIHADI: You are hired! " + j.getSkill().label() + " at "
                    + j.getArea().name() + ", " + SmsGateway.when(j.getStartDate()) + " " + j.getStartTime() + ". Rs" + amount + " is locked and safe. Ref " + g.getId(), Instant.now()));
        }
        feed.publish("hire", "🤝", display(e) + " hired " + display(w) + " · ₹"
                + String.format("%,d", amount) + " locked in escrow", w.getId(), e.getId(), j.getId());
        return g;
    }

    private void doRelease(Engagement g, boolean auto) {
        Employer e = employer(g.getEmployerId());
        Worker w = worker(g.getWorkerId());
        Job j = job(g.getJobId());
        Instant now = Instant.now();
        if (g.getCheckInAt() == null) g.setCheckInAt(now);
        g.setStatus(Engagement.Status.PAID);
        g.setPaidAt(now);
        g.setAutoReleased(auto);
        w.credit(g.getAmount());
        w.incCompleted();
        e.recordRelease(g.getAmount(), !auto);
        store.record(new Txn(store.nextTxnId(), Txn.Type.WAGE_CREDIT, w.getId(), g.getAmount(),
                "Wages from " + e.getName(), g.getId(), now));
        store.record(new Txn(store.nextTxnId(), Txn.Type.ESCROW_RELEASE, e.getId(), 0,
                "Released to " + display(w) + (auto ? " (auto)" : ""), g.getId(), now));
        if (!w.isSmartphone()) {
            store.smsThread(w.getPhone()).add(new SmsMessage(false, "DIHADI: Rs" + g.getAmount() + " credited from "
                    + e.getName() + ". Balance Rs" + w.getWalletBalance() + ". Reply PAISA to check.", now));
        }
        boolean jobDone = store.engagements().stream()
                .noneMatch(o -> o.getJobId().equals(j.getId()) && o.isActive());
        if (jobDone && j.getStatus() == Job.Status.FILLED) j.setStatus(Job.Status.CLOSED);
        feed.publish("paid", "₹", "₹" + String.format("%,d", g.getAmount()) + " paid to " + display(w)
                + (auto ? " (auto-released)" : " by " + display(e)), w.getId(), e.getId(), j.getId());
    }

    private void rateWorker(Engagement g, int stars) {
        checkStars(stars);
        Worker w = worker(g.getWorkerId());
        g.setRatingByEmployer(stars);
        w.addRating(stars);
        if (stars >= 4) w.endorse(job(g.getJobId()).getSkill());
    }

    private static void checkStars(int stars) {
        if (stars < 1 || stars > 5) throw ApiException.bad("Rating must be 1 to 5");
    }

    private Engagement engagementFor(String workerId, String engagementId) {
        Engagement g = engagement(engagementId);
        if (!g.getWorkerId().equalsIgnoreCase(workerId)) throw ApiException.forbidden("Not your job");
        return g;
    }

    private Worker worker(String id) { return store.worker(id).orElseThrow(() -> ApiException.notFound("Worker")); }
    private Employer employer(String id) { return store.employer(id).orElseThrow(() -> ApiException.notFound("Employer")); }
    private Job job(String id) { return store.job(id).orElseThrow(() -> ApiException.notFound("Job")); }
    private Engagement engagement(String id) { return store.engagement(id).orElseThrow(() -> ApiException.notFound("Engagement")); }

    private static LocalDate parseDate(String s) {
        LocalDate today = LocalDate.now();
        if (blank(s) || s.equalsIgnoreCase("today")) return today;
        if (s.equalsIgnoreCase("tomorrow")) return today.plusDays(1);
        try {
            LocalDate d = LocalDate.parse(s);
            if (d.isBefore(today) || d.isAfter(today.plusDays(30))) throw ApiException.bad("Start date must be within 30 days");
            return d;
        } catch (java.time.format.DateTimeParseException ex) {
            throw ApiException.bad("Invalid start date");
        }
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    /** "Ramesh Kumar" -> "Ramesh K." Used in public feeds to limit personal data exposure. */
    public static String display(Worker w) {
        return initials(w.getName());
    }

    /** Households are shown with a surname initial; businesses by their trading name. */
    public static String display(Employer e) {
        return e.getType() == Employer.Type.HOUSEHOLD ? initials(e.getName()) : e.getName();
    }

    private static String initials(String name) {
        String[] p = name.trim().split("\\s+");
        return p.length < 2 ? p[0] : p[0] + " " + p[p.length - 1].charAt(0) + ".";
    }
}
