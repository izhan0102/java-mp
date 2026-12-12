package com.dihadi.web;

import com.dihadi.model.Engagement;
import com.dihadi.model.Skill;
import com.dihadi.model.Txn;
import com.dihadi.model.Worker;
import com.dihadi.service.*;
import com.dihadi.store.DataStore;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Worker-facing API. The demo identifies the acting profile with an
 * {@code X-User} header (chosen on the landing page); a production build would
 * use OTP login and a session token instead.
 */
@RestController
@RequestMapping("/api/workers/{id}")
public class WorkerController {

    public record AvailabilityRequest(boolean available) { }
    public record WithdrawRequest(long amount, String upi) { }
    public record RateRequest(int stars) { }

    private final DataStore store;
    private final ViewService views;
    private final MarketplaceService market;
    private final PassportService passports;

    public WorkerController(DataStore store, ViewService views, MarketplaceService market, PassportService passports) {
        this.store = store;
        this.views = views;
        this.market = market;
        this.passports = passports;
    }

    @GetMapping
    public Map<String, Object> profile(@PathVariable String id, @RequestHeader("X-User") String user) {
        Auth.same(id, user);
        synchronized (store) {
            Worker w = store.worker(id).orElseThrow(() -> ApiException.notFound("Worker"));
            return Map.of("brief", views.brief(w), "phone", w.getPhone(), "lat", w.getLat(), "lng", w.getLng(),
                    "radiusKm", w.getTravelRadiusKm(), "wallet", w.getWalletBalance(), "language", w.getLanguage(),
                    "hired", w.getHiredCount(), "name", w.getName());
        }
    }

    @GetMapping("/jobs")
    public List<ViewService.JobCard> jobs(@PathVariable String id, @RequestHeader("X-User") String user,
                                          @RequestParam(required = false) String skill,
                                          @RequestParam(required = false) Double maxKm) {
        Auth.same(id, user);
        Skill s = skill == null || skill.isBlank() ? null : Skill.parse(skill);
        return views.jobsFor(id, s, maxKm);
    }

    @GetMapping("/engagements")
    public List<ViewService.EngagementView> engagements(@PathVariable String id, @RequestHeader("X-User") String user) {
        Auth.same(id, user);
        return views.engagementsOfWorker(id);
    }

    @PostMapping("/availability")
    public ViewService.WorkerBrief availability(@PathVariable String id, @RequestHeader("X-User") String user,
                                                @RequestBody AvailabilityRequest r) {
        Auth.same(id, user);
        return views.brief(market.setAvailability(id, r.available()));
    }

    @PostMapping("/apply/{jobId}")
    public ViewService.EngagementView apply(@PathVariable String id, @PathVariable String jobId,
                                            @RequestHeader("X-User") String user) {
        Auth.same(id, user);
        return views.view(market.apply(id, jobId, Engagement.Origin.APP));
    }

    @PostMapping("/engagements/{eid}/{action}")
    public ViewService.EngagementView act(@PathVariable String id, @PathVariable String eid, @PathVariable String action,
                                          @RequestHeader("X-User") String user,
                                          @RequestBody(required = false) RateRequest rate) {
        Auth.same(id, user);
        Engagement g = switch (action) {
            case "accept" -> market.accept(id, eid);
            case "decline", "withdraw" -> market.decline(id, eid);
            case "checkin" -> market.checkIn(id, eid);
            case "rate" -> market.rate(id.toUpperCase(), eid, rate == null ? 0 : rate.stars());
            default -> throw ApiException.notFound("Action");
        };
        return views.view(g);
    }

    @GetMapping("/wallet")
    public Map<String, Object> wallet(@PathVariable String id, @RequestHeader("X-User") String user) {
        Auth.same(id, user);
        return views.wallet(id);
    }

    @PostMapping("/withdraw")
    public Txn withdraw(@PathVariable String id, @RequestHeader("X-User") String user, @RequestBody WithdrawRequest r) {
        Auth.same(id, user);
        return market.withdraw(id, r.amount(), r.upi());
    }

    /** The passport is shareable by design, so it does not require the owner's header. */
    @GetMapping("/passport")
    public PassportService.Passport passport(@PathVariable String id) {
        return passports.passport(id);
    }
}
