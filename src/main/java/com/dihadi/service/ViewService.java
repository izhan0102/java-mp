package com.dihadi.service;

import com.dihadi.model.*;
import com.dihadi.store.DataStore;
import com.dihadi.web.ApiException;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/** Read-side: builds the JSON shapes the frontend consumes. */
@Service
public class ViewService {

    public record EmployerBrief(String id, String name, Employer.Type type, String area, boolean verified,
                                int payScore, double rating, int ratingCount, int jobsPaid) { }

    public record WorkerBrief(String id, String name, Skill primarySkill, List<Skill> skills, String area,
                              double rating, int ratingCount, int reliability, int completed, int years,
                              boolean available, boolean smartphone, boolean verified,
                              Map<Skill, Integer> endorsements) { }

    public record JobCard(Job job, EmployerBrief employer, MatchingEngine.Match match,
                          WageService.Assessment wage, String myStatus, String myEngagementId) { }

    public record EngagementView(Engagement engagement, Job job, EmployerBrief employer, WorkerBrief worker) { }

    public record Candidate(WorkerBrief worker, MatchingEngine.Match match, Engagement engagement) { }

    public record EmployerJob(Job job, WageService.Assessment wage, long applicants, long hired,
                              long working, long paid, long offered) { }

    private final DataStore store;
    private final MatchingEngine matcher;
    private final WageService wages;

    public ViewService(DataStore store, MatchingEngine matcher, WageService wages) {
        this.store = store;
        this.matcher = matcher;
        this.wages = wages;
    }

    public EmployerBrief brief(Employer e) {
        return new EmployerBrief(e.getId(), MarketplaceService.display(e), e.getType(), e.getArea().name(),
                e.isVerified(), e.getPayScore(), e.getRating(), e.getRatingCount(), e.getTotalReleases());
    }

    public WorkerBrief brief(Worker w) {
        return new WorkerBrief(w.getId(), MarketplaceService.display(w), w.primarySkill(), w.getSkills(),
                w.getArea().name(), w.getRating(), w.getRatingCount(), w.getReliability(), w.getCompletedCount(),
                w.getYearsExperience(), w.isAvailableToday(), w.isSmartphone(), w.isVerified(), w.getEndorsements());
    }

    /** Ranked job feed for a worker. */
    public List<JobCard> jobsFor(String workerId, Skill skillFilter, Double maxKm) {
        synchronized (store) {
            Worker w = store.worker(workerId).orElseThrow(() -> ApiException.notFound("Worker"));
            Map<String, Engagement> mine = store.engagements().stream()
                    .filter(g -> g.getWorkerId().equals(w.getId()))
                    .collect(Collectors.toMap(Engagement::getJobId, g -> g, (a, b) -> b));
            List<JobCard> cards = new ArrayList<>();
            for (Job j : store.jobs()) {
                if (j.getStatus() != Job.Status.OPEN) continue;
                if (skillFilter != null && j.getSkill() != skillFilter) continue;
                Employer e = store.employer(j.getEmployerId()).orElse(null);
                MatchingEngine.Match m = matcher.jobForWorker(w, j, e);
                if (m == null) continue;
                if (maxKm != null && m.km() > maxKm) continue;
                Engagement g = mine.get(j.getId());
                cards.add(new JobCard(j, e == null ? null : brief(e), m, wages.assess(j.getSkill(), j.getWage()),
                        g == null ? null : g.getStatus().name(), g == null ? null : g.getId()));
            }
            cards.sort(Comparator.comparingInt((JobCard c) -> c.match().score()).reversed());
            return cards;
        }
    }

    public List<EngagementView> engagementsOfWorker(String workerId) {
        synchronized (store) {
            store.worker(workerId).orElseThrow(() -> ApiException.notFound("Worker"));
            return store.engagements().stream()
                    .filter(g -> g.getWorkerId().equalsIgnoreCase(workerId))
                    .sorted(Comparator.comparing(Engagement::getCreatedAt).reversed())
                    .limit(60)
                    .map(this::view)
                    .toList();
        }
    }

    public EngagementView view(Engagement g) {
        Job j = store.job(g.getJobId()).orElseThrow();
        return new EngagementView(g, j, store.employer(g.getEmployerId()).map(this::brief).orElse(null),
                store.worker(g.getWorkerId()).map(this::brief).orElse(null));
    }

    public List<EmployerJob> jobsOfEmployer(String employerId) {
        synchronized (store) {
            store.employer(employerId).orElseThrow(() -> ApiException.notFound("Employer"));
            List<EmployerJob> out = new ArrayList<>();
            List<Job> list = store.jobs().stream()
                    .filter(j -> j.getEmployerId().equalsIgnoreCase(employerId))
                    .sorted(Comparator.comparing(Job::getPostedAt).reversed())
                    .limit(40)
                    .toList();
            for (Job j : list) {
                Map<Engagement.Status, Long> c = store.engagements().stream()
                        .filter(g -> g.getJobId().equals(j.getId()))
                        .collect(Collectors.groupingBy(Engagement::getStatus, Collectors.counting()));
                out.add(new EmployerJob(j, wages.assess(j.getSkill(), j.getWage()),
                        c.getOrDefault(Engagement.Status.APPLIED, 0L), c.getOrDefault(Engagement.Status.HIRED, 0L),
                        c.getOrDefault(Engagement.Status.WORKING, 0L), c.getOrDefault(Engagement.Status.PAID, 0L),
                        c.getOrDefault(Engagement.Status.OFFERED, 0L)));
            }
            return out;
        }
    }

    /** Applicants, offers and hires for a job, plus the best nearby available workers who have not applied yet. */
    public Map<String, Object> candidates(String employerId, String jobId) {
        synchronized (store) {
            Job j = store.job(jobId).orElseThrow(() -> ApiException.notFound("Job"));
            if (!j.getEmployerId().equalsIgnoreCase(employerId)) throw ApiException.forbidden("Not your job");
            List<Candidate> involved = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (Engagement g : store.engagements()) {
                if (!g.getJobId().equals(j.getId())) continue;
                Worker w = store.worker(g.getWorkerId()).orElseThrow();
                seen.add(w.getId());
                involved.add(new Candidate(brief(w), matcher.workerForJob(j, w), g));
            }
            involved.sort(Comparator.comparingInt((Candidate c) -> order(c.engagement().getStatus()))
                    .thenComparing(c -> -c.match().score()));

            List<Candidate> suggested = store.workers().stream()
                    .filter(w -> !seen.contains(w.getId()))
                    .filter(Worker::isAvailableToday)
                    .filter(w -> w.getSkills().contains(j.getSkill()))
                    .map(w -> new Candidate(brief(w), matcher.workerForJob(j, w), null))
                    .filter(c -> c.match().km() <= 15)
                    .sorted(Comparator.comparingInt((Candidate c) -> c.match().score()).reversed())
                    .limit(6)
                    .toList();
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("job", j);
            out.put("wage", wages.assess(j.getSkill(), j.getWage()));
            out.put("involved", involved);
            out.put("suggested", suggested);
            return out;
        }
    }

    private static int order(Engagement.Status s) {
        return switch (s) {
            case WORKING -> 0;
            case HIRED -> 1;
            case APPLIED -> 2;
            case OFFERED -> 3;
            case PAID -> 4;
            default -> 5;
        };
    }

    public Map<String, Object> wallet(String accountId) {
        synchronized (store) {
            List<Txn> txns = store.ledger().stream()
                    .filter(t -> t.accountId().equalsIgnoreCase(accountId))
                    .sorted(Comparator.comparing(Txn::at).reversed())
                    .limit(40)
                    .toList();
            long balance;
            long escrow = 0;
            Optional<Worker> w = store.worker(accountId);
            if (w.isPresent()) {
                balance = w.get().getWalletBalance();
                escrow = store.engagements().stream()
                        .filter(g -> g.getWorkerId().equals(w.get().getId()) && g.isActive())
                        .mapToLong(Engagement::getAmount).sum();
            } else {
                Employer e = store.employer(accountId).orElseThrow(() -> ApiException.notFound("Account"));
                balance = e.getWalletBalance();
                escrow = store.engagements().stream()
                        .filter(g -> g.getEmployerId().equals(e.getId()) && g.isActive())
                        .mapToLong(Engagement::getAmount).sum();
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("balance", balance);
            out.put("inEscrow", escrow);
            out.put("transactions", txns);
            return out;
        }
    }
}
