package com.dihadi.service;

import com.dihadi.model.*;
import com.dihadi.store.DataStore;
import com.dihadi.web.ApiException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

/**
 * Feature-phone access. Workers without a smartphone or data plan can use the
 * whole platform over plain SMS with short Hinglish keywords. Replies to a
 * numbered job list can be as short as "HAAN 1".
 */
@Service
public class SmsGateway {

    private static final Random RNG = new Random();

    private final DataStore store;
    private final ViewService views;
    private final MarketplaceService market;
    private final PassportService passports;
    private final ActivityFeed feed;
    /** Last job list sent to each phone, so "HAAN 2" can refer to the second item. */
    private final Map<String, List<String>> lastList = new HashMap<>();

    public SmsGateway(DataStore store, ViewService views, MarketplaceService market,
                      PassportService passports, ActivityFeed feed) {
        this.store = store;
        this.views = views;
        this.market = market;
        this.passports = passports;
        this.feed = feed;
    }

    public List<SmsMessage> receive(String phone, String text) {
        String p = DataStore.normalizePhone(phone);
        if (p.length() != 10) throw ApiException.bad("Enter a 10-digit mobile number");
        if (text == null || text.isBlank()) throw ApiException.bad("Empty message");
        if (text.length() > 160) throw ApiException.bad("SMS is limited to 160 characters");
        List<SmsMessage> thread = store.smsThread(p);
        synchronized (store) {
            thread.add(new SmsMessage(true, text.trim(), Instant.now()));
        }
        String reply;
        try {
            reply = handle(p, text.trim());
        } catch (ApiException e) {
            reply = "Sorry: " + e.getMessage() + ". Send MADAD for help.";
        }
        synchronized (store) {
            thread.add(new SmsMessage(false, reply, Instant.now()));
            return List.copyOf(thread);
        }
    }

    public List<SmsMessage> thread(String phone) {
        synchronized (store) {
            return List.copyOf(store.smsThread(phone));
        }
    }

    private String handle(String phone, String text) {
        String[] parts = text.split("\\s+");
        String cmd = parts[0].toUpperCase();
        String arg = parts.length > 1 ? text.substring(text.indexOf(' ') + 1).trim() : "";

        if (cmd.equals("REGISTER") || cmd.equals("JUDO")) return register(phone, parts);
        if (cmd.equals("HELP") || cmd.equals("MADAD") || cmd.equals("?")) return help();

        Optional<Worker> ow = store.workerByPhone(phone);
        if (ow.isEmpty()) {
            return "Welcome to Dihadi! Register free: REGISTER <name> <skill> <area>. Eg: REGISTER Raju MASON Jayanagar";
        }
        Worker w = ow.get();
        return switch (cmd) {
            case "JOB", "JOBS", "KAAM" -> jobs(phone, w, arg);
            case "HAAN", "YES", "APPLY", "HA" -> yes(phone, w, arg);
            case "NA", "NO", "NAHI" -> no(w, arg);
            case "STATUS", "HAAL" -> status(w);
            case "AAJ", "FREE", "AVAILABLE" -> {
                market.setAvailability(w.getId(), true);
                yield "Done. Employers nearby can now see you are free today. Send KAAM to see jobs.";
            }
            case "BUSY", "CHUTTI" -> {
                market.setAvailability(w.getId(), false);
                yield "OK, marked busy for today. Send AAJ when free again.";
            }
            case "PAISA", "BALANCE" -> balance(w);
            case "AAYA", "IN", "ARRIVED" -> checkIn(w);
            case "PATRA", "PASSPORT" -> passport(w);
            default -> "Did not understand \"" + parts[0] + "\". Send KAAM for jobs, STATUS for your work, PAISA for balance, MADAD for help.";
        };
    }

    private String help() {
        return "DIHADI: KAAM=jobs, KAAM PAINTER=by trade, HAAN 1=apply, AAJ=free today, AAYA=reached site, "
                + "STATUS, PAISA=balance, PATRA=work passport";
    }

    private String register(String phone, String[] parts) {
        synchronized (store) {
            if (store.workerByPhone(phone).isPresent()) return "This number is already registered. Send KAAM for jobs.";
            int skillIdx = -1;
            for (int i = 1; i < parts.length; i++) {
                if (Skill.parse(parts[i]) != null) { skillIdx = i; break; }
            }
            if (skillIdx < 2) return "Format: REGISTER <name> <skill> <area>. Eg: REGISTER Raju MASON Jayanagar";
            String name = String.join(" ", Arrays.copyOfRange(parts, 1, skillIdx));
            Skill skill = Skill.parse(parts[skillIdx]);
            String areaText = String.join(" ", Arrays.copyOfRange(parts, skillIdx + 1, parts.length));
            Area area = Area.byName(areaText);
            if (area == null) area = Area.byName(areaText.split(" ")[0]);
            if (area == null) return "Area not found. Try: Jayanagar, Whitefield, HSR, Peenya, Hebbal...";
            if (name.length() > 40) return "Name too long.";

            Worker w = new Worker(store.nextWorkerId(), capitalize(name), phone);
            w.getSkills().add(skill);
            w.setArea(area);
            w.setLocation(area.lat() + (RNG.nextDouble() - .5) * .01, area.lng() + (RNG.nextDouble() - .5) * .01);
            w.setLanguage("Hindi");
            w.setSmartphone(false);
            w.setAvailableToday(true);
            w.setJoined(LocalDate.now());
            store.save(w);
            feed.publish("join", "👋", MarketplaceService.display(w) + " joined by SMS as " + skill.label()
                    + " in " + area.name(), w.getId());
            return "Welcome " + w.getName() + "! ID " + w.getId() + ". Registered as " + skill.label() + ", "
                    + area.name() + ". Send KAAM to see jobs near you.";
        }
    }

    private String jobs(String phone, Worker w, String arg) {
        Skill filter = arg.isBlank() ? null : Skill.parse(arg);
        if (!arg.isBlank() && filter == null) return "Unknown trade \"" + arg + "\". Try KAAM MASON, KAAM PAINTER, KAAM HELPER.";
        List<ViewService.JobCard> cards = views.jobsFor(w.getId(), filter, null).stream()
                .filter(c -> c.myStatus() == null)
                .limit(3)
                .toList();
        if (cards.isEmpty()) return "No new jobs near you right now. Send AAJ so employers can find you.";
        List<String> ids = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        int i = 1;
        for (ViewService.JobCard c : cards) {
            Job j = c.job();
            ids.add(j.getId());
            sb.append(i++).append(") ").append(j.getSkill().label()).append(", ").append(j.getArea().name())
                    .append(" ").append(c.match().km()).append("km, Rs").append(j.getWage()).append("/day");
            if (j.getDays() > 1) sb.append(" x").append(j.getDays());
            sb.append("\n");
        }
        synchronized (lastList) {
            lastList.put(phone, ids);
        }
        sb.append("Reply HAAN 1 to apply.");
        return sb.toString();
    }

    private String yes(String phone, Worker w, String arg) {
        String ref = arg.toUpperCase();
        if (ref.isBlank()) {
            Optional<Engagement> offer = latest(w, Engagement.Status.OFFERED);
            if (offer.isPresent()) ref = offer.get().getId();
            else return "Reply HAAN 1 (from the KAAM list) or HAAN <job id>.";
        }
        if (ref.matches("\\d")) {
            List<String> ids;
            synchronized (lastList) {
                ids = lastList.getOrDefault(phone, List.of());
            }
            int idx = Integer.parseInt(ref) - 1;
            if (idx < 0 || idx >= ids.size()) return "Send KAAM first, then HAAN 1, 2 or 3.";
            ref = ids.get(idx);
        }
        if (ref.startsWith("A")) {
            Engagement g = market.accept(w.getId(), ref);
            Job j = store.job(g.getJobId()).orElseThrow();
            return "Confirmed! " + j.getSkill().label() + " at " + j.getArea().name() + ", " + when(j.getStartDate()) + " "
                    + j.getStartTime() + ". Rs" + g.getAmount() + " locked for you. Send AAYA when you reach.";
        }
        if (ref.startsWith("J")) {
            Engagement g = market.apply(w.getId(), ref, Engagement.Origin.SMS);
            Job j = store.job(g.getJobId()).orElseThrow();
            return "Applied for " + j.getSkill().label() + " in " + j.getArea().name() + " (ref " + g.getId()
                    + "). We will SMS you when the employer confirms.";
        }
        return "Could not find \"" + arg + "\". Send KAAM for the job list.";
    }

    private String no(Worker w, String arg) {
        String ref = arg.toUpperCase();
        if (ref.isBlank()) ref = latest(w, Engagement.Status.OFFERED).map(Engagement::getId).orElse("");
        if (ref.isBlank()) return "No pending offers.";
        market.decline(w.getId(), ref);
        return "OK, declined " + ref + ".";
    }

    private String status(Worker w) {
        List<ViewService.EngagementView> list = views.engagementsOfWorker(w.getId()).stream()
                .filter(v -> v.engagement().isActive() || v.engagement().isPending())
                .limit(4)
                .toList();
        if (list.isEmpty()) return "No active jobs. Send KAAM to find work.";
        StringBuilder sb = new StringBuilder();
        for (ViewService.EngagementView v : list) {
            sb.append(v.engagement().getId()).append(" ").append(v.job().getSkill().label()).append(", ")
                    .append(v.job().getArea().name()).append(": ").append(label(v.engagement().getStatus())).append("\n");
        }
        return sb.toString().trim();
    }

    private String balance(Worker w) {
        long escrow = store.engagements().stream()
                .filter(g -> g.getWorkerId().equals(w.getId()) && g.isActive())
                .mapToLong(Engagement::getAmount).sum();
        return "Balance Rs" + w.getWalletBalance() + (escrow > 0 ? ". Rs" + escrow + " locked for jobs in progress" : "")
                + ". Withdraw at any Dihadi kiosk or UPI.";
    }

    private String checkIn(Worker w) {
        Engagement g = latest(w, Engagement.Status.HIRED)
                .orElseThrow(() -> ApiException.conflict("no confirmed job to check in to"));
        market.checkIn(w.getId(), g.getId());
        return "Check-in recorded at " + java.time.LocalTime.now().withNano(0).withSecond(0)
                + ". Your wages are safe. They will be released when work is done.";
    }

    private String passport(Worker w) {
        PassportService.Passport p = passports.passport(w.getId());
        return "Kaam Patra " + p.code() + ": " + p.daysWorked() + " days worked, Rs" + p.totalEarned()
                + " earned, " + p.worker().rating() + " stars. Show this code at bank or NGO to verify.";
    }

    private Optional<Engagement> latest(Worker w, Engagement.Status status) {
        synchronized (store) {
            return store.engagements().stream()
                    .filter(g -> g.getWorkerId().equals(w.getId()) && g.getStatus() == status)
                    .max(Comparator.comparing(Engagement::getCreatedAt));
        }
    }

    private static String label(Engagement.Status s) {
        return switch (s) {
            case APPLIED -> "waiting for employer";
            case OFFERED -> "offer, reply HAAN";
            case HIRED -> "confirmed, wages locked";
            case WORKING -> "checked in";
            default -> s.name().toLowerCase();
        };
    }

    static String when(LocalDate d) {
        LocalDate today = LocalDate.now();
        if (d.equals(today)) return "today";
        if (d.equals(today.plusDays(1))) return "tomorrow";
        return d.getDayOfMonth() + " " + d.getMonth().toString().charAt(0) + d.getMonth().toString().substring(1, 3).toLowerCase();
    }

    private static String capitalize(String s) {
        StringBuilder sb = new StringBuilder();
        for (String p : s.toLowerCase().split("\\s+")) {
            if (p.isEmpty()) continue;
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1)).append(' ');
        }
        return sb.toString().trim();
    }
}
