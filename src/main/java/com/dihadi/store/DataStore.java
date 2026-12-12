package com.dihadi.store;

import com.dihadi.model.*;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory data store. All data is simulated and regenerated on every start.
 * Mutations go through services that synchronize on this object, so the
 * background simulator and HTTP requests never interleave half-finished updates.
 */
@Component
public class DataStore {

    /** Personas offered on the landing page. The simulator never acts on their behalf. */
    public static final List<String> FEATURED_WORKERS = List.of("W101", "W102", "W103");
    public static final List<String> FEATURED_EMPLOYERS = List.of("E201", "E202", "E203");

    private final Map<String, Worker> workers = new LinkedHashMap<>();
    private final Map<String, Employer> employers = new LinkedHashMap<>();
    private final Map<String, Job> jobs = new LinkedHashMap<>();
    private final Map<String, Engagement> engagements = new LinkedHashMap<>();
    private final List<Txn> ledger = new ArrayList<>();
    private final Map<String, List<SmsMessage>> smsThreads = new HashMap<>();

    private final AtomicInteger workerSeq = new AtomicInteger(100);
    private final AtomicInteger employerSeq = new AtomicInteger(200);
    private final AtomicInteger jobSeq = new AtomicInteger(1000);
    private final AtomicInteger engagementSeq = new AtomicInteger(5000);
    private final AtomicLong txnSeq = new AtomicLong(90000);
    private final AtomicInteger blockedBelowMinimum = new AtomicInteger();

    public String nextWorkerId() { return "W" + workerSeq.incrementAndGet(); }
    public String nextEmployerId() { return "E" + employerSeq.incrementAndGet(); }
    public String nextJobId() { return "J" + jobSeq.incrementAndGet(); }
    public String nextEngagementId() { return "A" + engagementSeq.incrementAndGet(); }
    public String nextTxnId() { return "T" + txnSeq.incrementAndGet(); }

    public void save(Worker w) { workers.put(w.getId(), w); }
    public void save(Employer e) { employers.put(e.getId(), e); }
    public void save(Job j) { jobs.put(j.getId(), j); }
    public void save(Engagement e) { engagements.put(e.getId(), e); }
    public void record(Txn t) { ledger.add(t); }

    public Optional<Worker> worker(String id) { return Optional.ofNullable(id == null ? null : workers.get(id.toUpperCase())); }
    public Optional<Employer> employer(String id) { return Optional.ofNullable(id == null ? null : employers.get(id.toUpperCase())); }
    public Optional<Job> job(String id) { return Optional.ofNullable(id == null ? null : jobs.get(id.toUpperCase())); }
    public Optional<Engagement> engagement(String id) { return Optional.ofNullable(id == null ? null : engagements.get(id.toUpperCase())); }

    public Optional<Worker> workerByPhone(String phone) {
        String p = normalizePhone(phone);
        return workers.values().stream().filter(w -> normalizePhone(w.getPhone()).equals(p)).findFirst();
    }

    public Collection<Worker> workers() { return workers.values(); }
    public Collection<Employer> employers() { return employers.values(); }
    public Collection<Job> jobs() { return jobs.values(); }
    public Collection<Engagement> engagements() { return engagements.values(); }
    public List<Txn> ledger() { return ledger; }

    public List<SmsMessage> smsThread(String phone) {
        return smsThreads.computeIfAbsent(normalizePhone(phone), k -> new ArrayList<>());
    }

    public int blockedBelowMinimum() { return blockedBelowMinimum.get(); }
    public void incBlockedBelowMinimum() { blockedBelowMinimum.incrementAndGet(); }

    public static boolean isFeatured(String id) {
        return FEATURED_WORKERS.contains(id) || FEATURED_EMPLOYERS.contains(id);
    }

    public static String normalizePhone(String phone) {
        if (phone == null) return "";
        String digits = phone.replaceAll("\\D", "");
        return digits.length() > 10 ? digits.substring(digits.length() - 10) : digits;
    }
}
