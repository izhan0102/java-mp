package com.dihadi.service;

import com.dihadi.model.*;
import com.dihadi.store.DataStore;
import com.dihadi.web.ApiException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;

/**
 * Kaam Patra (Work Passport): a verifiable record of a worker's paid work
 * history, built only from escrow-settled engagements so it cannot be faked.
 * It doubles as income proof for loans, rentals and welfare schemes.
 */
@Service
public class PassportService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final String SALT = "dihadi-passport-v1";

    public record Entry(LocalDate date, String employer, Skill skill, String area, int days, long amount,
                        Integer rating, String ref) { }

    public record Month(String label, long earned, int days) { }

    public record Passport(String code, ViewService.WorkerBrief worker, String phoneMasked, LocalDate memberSince,
                           int daysWorked, long totalEarned, int employers, int repeatEmployers,
                           long avgMonthlyIncome, List<Month> months, List<Entry> history, LocalDate issued) { }

    private final DataStore store;
    private final ViewService views;

    public PassportService(DataStore store, ViewService views) {
        this.store = store;
        this.views = views;
    }

    public Passport passport(String workerId) {
        synchronized (store) {
            Worker w = store.worker(workerId).orElseThrow(() -> ApiException.notFound("Worker"));
            return build(w);
        }
    }

    public Passport verify(String code) {
        synchronized (store) {
            String c = code == null ? "" : code.trim().toUpperCase();
            return store.workers().stream()
                    .filter(w -> codeFor(w.getId()).equals(c))
                    .findFirst()
                    .map(this::build)
                    .orElseThrow(() -> ApiException.notFound("Passport"));
        }
    }

    private Passport build(Worker w) {
        List<Engagement> paid = store.engagements().stream()
                .filter(g -> g.getWorkerId().equals(w.getId()) && g.getStatus() == Engagement.Status.PAID)
                .sorted(Comparator.comparing(Engagement::getPaidAt).reversed())
                .toList();

        int days = 0;
        long earned = 0;
        Map<String, Integer> perEmployer = new HashMap<>();
        Map<YearMonth, long[]> monthly = new TreeMap<>();
        List<Entry> history = new ArrayList<>();
        for (Engagement g : paid) {
            Job j = store.job(g.getJobId()).orElseThrow();
            Employer e = store.employer(g.getEmployerId()).orElseThrow();
            days += j.getDays();
            earned += g.getAmount();
            perEmployer.merge(e.getId(), 1, Integer::sum);
            LocalDate d = g.getPaidAt().atZone(ZONE).toLocalDate();
            long[] m = monthly.computeIfAbsent(YearMonth.from(d), k -> new long[2]);
            m[0] += g.getAmount();
            m[1] += j.getDays();
            if (history.size() < 25) {
                history.add(new Entry(d, MarketplaceService.display(e), j.getSkill(), j.getArea().name(),
                        j.getDays(), g.getAmount(), g.getRatingByEmployer(), g.getId()));
            }
        }

        YearMonth now = YearMonth.now(ZONE);
        List<Month> months = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = now.minusMonths(i);
            long[] m = monthly.getOrDefault(ym, new long[2]);
            months.add(new Month(ym.getMonth().toString().substring(0, 3), m[0], (int) m[1]));
        }
        long last3 = months.subList(2, 5).stream().mapToLong(Month::earned).sum();
        int repeat = (int) perEmployer.values().stream().filter(v -> v > 1).count();
        String phone = w.getPhone();
        String masked = phone.length() > 4 ? "•••• ••" + phone.substring(phone.length() - 4) : phone;

        return new Passport(codeFor(w.getId()), views.brief(w), masked, w.getJoined(), days, earned,
                perEmployer.size(), repeat, last3 / 3, months, history, LocalDate.now(ZONE));
    }

    static String codeFor(String workerId) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest((SALT + workerId).getBytes(StandardCharsets.UTF_8));
            String hex = HexFormat.of().formatHex(h).toUpperCase();
            return "DH-" + hex.substring(0, 4) + "-" + hex.substring(4, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
