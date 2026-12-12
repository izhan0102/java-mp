package com.dihadi.web;

import com.dihadi.model.Activity;
import com.dihadi.model.Area;
import com.dihadi.model.Skill;
import com.dihadi.service.*;
import com.dihadi.store.DataStore;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;

/** Endpoints that need no profile: metadata, stats, live feed, wage check, passport verification. */
@RestController
@RequestMapping("/api")
public class PublicController {

    private final DataStore store;
    private final ViewService views;
    private final InsightsService insights;
    private final ActivityFeed feed;
    private final WageService wages;
    private final PassportService passports;

    public PublicController(DataStore store, ViewService views, InsightsService insights, ActivityFeed feed,
                            WageService wages, PassportService passports) {
        this.store = store;
        this.views = views;
        this.insights = insights;
        this.feed = feed;
        this.wages = wages;
        this.passports = passports;
    }

    @GetMapping("/meta")
    public Map<String, Object> meta() {
        List<Map<String, Object>> skills = new ArrayList<>();
        for (Skill s : Skill.values()) {
            skills.add(Map.of("code", s.name(), "label", s.label(), "hindi", s.hindi(), "icon", s.icon(), "minWage", s.minWage()));
        }
        List<Map<String, Object>> personas = new ArrayList<>();
        synchronized (store) {
            for (String id : DataStore.FEATURED_WORKERS) {
                store.worker(id).ifPresent(w -> personas.add(Map.of("id", w.getId(), "role", "worker", "name", w.getName(),
                        "subtitle", w.primarySkill().label() + " · " + w.getArea().name(),
                        "icon", w.primarySkill().icon(), "smartphone", w.isSmartphone(), "phone", w.getPhone())));
            }
            for (String id : DataStore.FEATURED_EMPLOYERS) {
                store.employer(id).ifPresent(e -> personas.add(Map.of("id", e.getId(), "role", "employer", "name", e.getName(),
                        "subtitle", label(e.getType()) + " · " + e.getArea().name(), "icon", icon(e.getType()),
                        "smartphone", true, "phone", e.getPhone())));
            }
        }
        return Map.of("skills", skills, "areas", Area.ALL, "personas", personas);
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        return insights.stats();
    }

    @GetMapping("/insights")
    public Map<String, Object> insights() {
        return insights.insights();
    }

    @GetMapping("/activity")
    public List<Activity> activity(@RequestParam(defaultValue = "20") int limit) {
        return feed.recent(Math.max(1, Math.min(limit, 60)));
    }

    @GetMapping(value = "/stream", produces = "text/event-stream")
    public SseEmitter stream() {
        return feed.subscribe();
    }

    @GetMapping("/wage-check")
    public WageService.Assessment wageCheck(@RequestParam String skill, @RequestParam int wage) {
        Skill s = Skill.parse(skill);
        if (s == null) throw ApiException.bad("Unknown trade");
        synchronized (store) {
            return wages.assess(s, wage);
        }
    }

    /** City map data: open jobs and available workers as anonymous points. */
    @GetMapping("/map")
    public Map<String, Object> map() {
        synchronized (store) {
            List<Map<String, Object>> jobs = store.jobs().stream()
                    .filter(j -> j.getStatus() == com.dihadi.model.Job.Status.OPEN)
                    .map(j -> Map.<String, Object>of("lat", j.getLat(), "lng", j.getLng(), "skill", j.getSkill(), "id", j.getId()))
                    .toList();
            List<Map<String, Object>> workers = store.workers().stream()
                    .filter(com.dihadi.model.Worker::isAvailableToday)
                    .map(w -> Map.<String, Object>of("lat", w.getLat(), "lng", w.getLng(), "skill", w.primarySkill()))
                    .toList();
            return Map.of("jobs", jobs, "workers", workers, "areas", Area.ALL);
        }
    }

    @GetMapping("/passport/verify/{code}")
    public PassportService.Passport verify(@PathVariable String code) {
        return passports.verify(code);
    }

    private static String label(com.dihadi.model.Employer.Type t) {
        return switch (t) {
            case HOUSEHOLD -> "Household";
            case CONTRACTOR -> "Contractor";
            case BUSINESS -> "Business";
        };
    }

    private static String icon(com.dihadi.model.Employer.Type t) {
        return switch (t) {
            case HOUSEHOLD -> "🏠";
            case CONTRACTOR -> "🏗️";
            case BUSINESS -> "🏬";
        };
    }
}
