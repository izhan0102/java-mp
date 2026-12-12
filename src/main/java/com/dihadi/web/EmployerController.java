package com.dihadi.web;

import com.dihadi.model.Employer;
import com.dihadi.model.Engagement;
import com.dihadi.model.Job;
import com.dihadi.model.Txn;
import com.dihadi.service.MarketplaceService;
import com.dihadi.service.ViewService;
import com.dihadi.store.DataStore;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/employers/{id}")
public class EmployerController {

    public record InviteRequest(String workerId) { }
    public record TopUpRequest(long amount) { }
    public record ActionRequest(Integer stars) { }

    private final DataStore store;
    private final ViewService views;
    private final MarketplaceService market;

    public EmployerController(DataStore store, ViewService views, MarketplaceService market) {
        this.store = store;
        this.views = views;
        this.market = market;
    }

    @GetMapping
    public Map<String, Object> profile(@PathVariable String id, @RequestHeader("X-User") String user) {
        Auth.same(id, user);
        synchronized (store) {
            Employer e = store.employer(id).orElseThrow(() -> ApiException.notFound("Employer"));
            return Map.of("brief", views.brief(e), "name", e.getName(), "wallet", e.getWalletBalance(),
                    "totalPaid", e.getTotalPaid(), "lat", e.getLat(), "lng", e.getLng(), "phone", e.getPhone());
        }
    }

    @GetMapping("/jobs")
    public List<ViewService.EmployerJob> jobs(@PathVariable String id, @RequestHeader("X-User") String user) {
        Auth.same(id, user);
        return views.jobsOfEmployer(id);
    }

    @PostMapping("/jobs")
    @ResponseStatus(HttpStatus.CREATED)
    public Job post(@PathVariable String id, @RequestHeader("X-User") String user,
                    @RequestBody MarketplaceService.JobRequest r) {
        Auth.same(id, user);
        return market.postJob(id.toUpperCase(), r);
    }

    @PostMapping("/jobs/{jobId}/close")
    public Job close(@PathVariable String id, @PathVariable String jobId, @RequestHeader("X-User") String user) {
        Auth.same(id, user);
        return market.closeJob(id.toUpperCase(), jobId);
    }

    @GetMapping("/jobs/{jobId}/candidates")
    public Map<String, Object> candidates(@PathVariable String id, @PathVariable String jobId,
                                          @RequestHeader("X-User") String user) {
        Auth.same(id, user);
        return views.candidates(id, jobId);
    }

    @PostMapping("/jobs/{jobId}/invite")
    public ViewService.EngagementView invite(@PathVariable String id, @PathVariable String jobId,
                                             @RequestHeader("X-User") String user, @RequestBody InviteRequest r) {
        Auth.same(id, user);
        return views.view(market.invite(id.toUpperCase(), jobId, r.workerId()));
    }

    @PostMapping("/engagements/{eid}/{action}")
    public ViewService.EngagementView act(@PathVariable String id, @PathVariable String eid, @PathVariable String action,
                                          @RequestHeader("X-User") String user,
                                          @RequestBody(required = false) ActionRequest r) {
        Auth.same(id, user);
        String me = id.toUpperCase();
        Integer stars = r == null ? null : r.stars();
        Engagement g = switch (action) {
            case "hire" -> market.hire(me, eid);
            case "reject" -> market.reject(me, eid);
            case "release" -> market.release(me, eid, stars);
            case "noshow" -> market.noShow(me, eid);
            case "rate" -> market.rate(me, eid, stars == null ? 0 : stars);
            default -> throw ApiException.notFound("Action");
        };
        return views.view(g);
    }

    @GetMapping("/wallet")
    public Map<String, Object> wallet(@PathVariable String id, @RequestHeader("X-User") String user) {
        Auth.same(id, user);
        return views.wallet(id.toUpperCase());
    }

    @PostMapping("/topup")
    public Txn topUp(@PathVariable String id, @RequestHeader("X-User") String user, @RequestBody TopUpRequest r) {
        Auth.same(id, user);
        return market.topUp(id.toUpperCase(), r.amount());
    }
}
