package com.dihadi.service;

import com.dihadi.model.*;
import com.dihadi.store.DataStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.*;
import java.util.*;

/**
 * Generates a realistic simulated city: workers, employers, four months of
 * settled work history, today's open jobs and some in-flight hires.
 * Seeded with a fixed random seed so every start looks the same.
 */
@Component
@Order(1)
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    static final String[] MALE = {"Ramesh", "Suresh", "Raju", "Mahesh", "Manjunath", "Ravi", "Venkatesh", "Imran",
            "Arjun", "Basavaraj", "Prakash", "Ganesh", "Shankar", "Mohan", "Iqbal", "Santosh", "Naveen", "Kiran",
            "Anil", "Dinesh", "Rafiq", "Murugan", "Krishna", "Yusuf", "Harish", "Lokesh", "Sunil", "Deepak",
            "Bablu", "Raghu", "Manoj", "Ajay", "Vijay", "Sanjay", "Pappu", "Govind", "Chandan", "Abdul"};
    static final String[] FEMALE = {"Lakshmi", "Savitri", "Kavitha", "Geetha", "Shanthi", "Fatima", "Meena",
            "Radha", "Sunita", "Parvathi", "Asha", "Rekha", "Nagamma", "Yellamma", "Saroja", "Shabana", "Pooja",
            "Anitha", "Rani", "Mary"};
    static final String[] SURNAMES = {"Kumar", "Gowda", "Naik", "Reddy", "Shaikh", "Yadav", "Patil", "Singh",
            "Das", "Murthy", "Khan", "Devi", "Rao", "Hegde", "Pasha", "Mondal", "Prasad", "Shetty", "Ansari", "Bai"};

    static final String[] HOUSEHOLDS = {"Priya Sharma", "Anand Iyer", "Neha Kapoor", "Rahul Menon", "Sneha Rao",
            "Vikram Joshi", "Divya Nair", "Arvind Bhat", "Meera Pillai", "Karthik Subramanian", "Ayesha Siddiqui",
            "Rohan Desai", "Shalini Gupta", "Farhan Ali", "Nandini Reddy", "Suresh Hegde"};
    static final String[] CONTRACTORS = {"BuildRight Contractors", "Shree Sai Builders", "Nandi Infra Works",
            "Green Valley Homes", "Mahalakshmi Constructions", "Urban Nest Interiors", "Royal Tiles & Marble Works",
            "Sri Balaji Electricals", "Classic Painters & Co", "Deccan Plumbing Services", "Sapthagiri Developers",
            "Metro Fabrication Works"};
    static final String[] BUSINESSES = {"Hotel Annapoorna", "FreshKart Logistics", "Spice Route Caterers",
            "Sunrise Apartments RWA", "QuickMove Packers", "City Mart Wholesale", "Green Leaf Farms",
            "Shanthi Function Hall", "Bluedart Hub Peenya", "Brigade Society Services", "Udupi Grand Foods",
            "Lotus Event Services", "Rapid Courier Point", "Silk Board Warehouse", "Garden City Nursery",
            "Vishal Garments Unit"};

    static final Map<Skill, String[][]> TEMPLATES = new EnumMap<>(Skill.class);

    static {
        TEMPLATES.put(Skill.HELPER, new String[][]{
                {"Site helper for slab casting", "Carry cement, sand and help masons on a 3-floor building."},
                {"Shifting helper", "Help move furniture and boxes from 2nd floor flat. Lift available."},
                {"Debris clearing", "Clear construction debris from plot and load into tractor."}});
        TEMPLATES.put(Skill.MASON, new String[][]{
                {"Compound wall construction", "Brick compound wall, about 60 ft. Material ready on site."},
                {"Plastering work", "Internal plastering for 2BHK. Scaffolding provided."},
                {"Bathroom wall repair", "Break and rebuild damaged bathroom wall portion."}});
        TEMPLATES.put(Skill.PAINTER, new String[][]{
                {"2BHK interior painting", "Two coats emulsion, putty already done. Paint supplied."},
                {"Exterior wall painting", "Ground + 1 house exterior. Weather coat paint provided."},
                {"Grill and gate painting", "Scrape and enamel paint main gate and window grills."}});
        TEMPLATES.put(Skill.PLUMBER, new String[][]{
                {"Kitchen sink and tap fitting", "Install new sink, two taps and fix leakage below."},
                {"Overhead tank line repair", "Leak in tank pipeline on terrace. Replace PVC section."},
                {"Bathroom fittings", "Fix shower, geyser connection and commode in new flat."}});
        TEMPLATES.put(Skill.ELECTRICIAN, new String[][]{
                {"House wiring check", "Frequent tripping. Check MCB and rewire two rooms."},
                {"Fan and light installation", "Install 6 fans and 12 LED panels in new office."},
                {"Inverter connection", "Connect inverter to 4 points and earthing check."}});
        TEMPLATES.put(Skill.CARPENTER, new String[][]{
                {"Wardrobe repair", "Hinges and channel replacement for 3 wardrobes."},
                {"Door fixing", "Fit 4 new flush doors with locks and stoppers."},
                {"Modular kitchen assembly", "Assemble modular units, all parts and drawings provided."}});
        TEMPLATES.put(Skill.TILE_WORKER, new String[][]{
                {"Floor tiling 600 sq ft", "Vitrified 2x2 tiles for hall and bedrooms."},
                {"Bathroom wall tiles", "Wall tiles up to 7 ft in two bathrooms."},
                {"Terrace tiling", "Clay tiles on terrace with slope for drainage."}});
        TEMPLATES.put(Skill.WELDER, new String[][]{
                {"Gate fabrication", "Weld and fit new MS gate, design provided."},
                {"Staircase railing", "Weld SS railing for internal staircase."},
                {"Shed frame repair", "Repair rusted frame of tin shed at warehouse."}});
        TEMPLATES.put(Skill.CLEANER, new String[][]{
                {"Deep cleaning 3BHK", "Full house cleaning after renovation. Materials provided."},
                {"Office cleaning", "Daily cleaning for small office, 3 hours."},
                {"Function hall cleanup", "Post-event cleanup of hall and kitchen area."}});
        TEMPLATES.put(Skill.COOK, new String[][]{
                {"Cook for wedding function", "South Indian meals for 150 guests, assist head cook."},
                {"Hotel kitchen helper cook", "Breakfast shift: dosa, idli, chutney."},
                {"Home cook for family event", "Lunch for 25 people, North Indian menu."}});
        TEMPLATES.put(Skill.DRIVER, new String[][]{
                {"Tempo driver for shifting", "Drive Tata Ace, local shifting. Licence required."},
                {"Delivery van driver", "Wholesale deliveries across 12 shops."},
                {"Car driver for the day", "Airport drop and local errands."}});
        TEMPLATES.put(Skill.LOADER, new String[][]{
                {"Truck unloading", "Unload 2 trucks of rice bags at warehouse."},
                {"Warehouse loading", "Load cartons into delivery vans, morning shift."},
                {"Cement bag unloading", "Unload 300 cement bags at site."}});
        TEMPLATES.put(Skill.GARDENER, new String[][]{
                {"Garden maintenance", "Trim hedges, mow lawn, clean plant beds."},
                {"Terrace garden setup", "Set up 30 grow bags with soil mix."},
                {"Apartment landscape work", "Weeding and replanting in common area."}});
        TEMPLATES.put(Skill.SECURITY, new String[][]{
                {"Night security for site", "Guard construction site 8pm to 8am."},
                {"Event security", "Crowd and gate management for function."},
                {"Apartment gate duty", "Relief guard for 2 days at apartment gate."}});
        TEMPLATES.put(Skill.DELIVERY, new String[][]{
                {"Parcel delivery (own bike)", "40 to 60 parcels, local area, petrol extra."},
                {"Grocery delivery runs", "Deliver orders from store, bike provided."},
                {"Document courier", "Office documents pickup and drop, 15 stops."}});
    }

    static final String[] PERKS = {"Lunch provided", "Tea & snacks", "Travel paid", "Tools provided", "Overtime paid"};

    private final DataStore store;
    private final MarketplaceService market;
    private final Random rnd = new Random(7);

    public DataSeeder(DataStore store, MarketplaceService market) {
        this.store = store;
        this.market = market;
    }

    @Override
    public void run(ApplicationArguments args) {
        synchronized (store) {
            seedEmployers();
            seedWorkers();
            seedHistory();
            seedOpenJobs();
            seedInFlight();
        }
        log.info("Seeded {} workers, {} employers, {} jobs, {} engagements",
                store.workers().size(), store.employers().size(), store.jobs().size(), store.engagements().size());
    }

    // ------------------------------------------------------------------ people

    private void seedEmployers() {
        employer("Priya Sharma", Employer.Type.HOUSEHOLD, "Indiranagar", 25_000, true);
        employer("BuildRight Contractors", Employer.Type.CONTRACTOR, "Whitefield", 150_000, true);
        employer("Hotel Annapoorna", Employer.Type.BUSINESS, "Jayanagar", 60_000, true);
        for (String n : Arrays.copyOfRange(HOUSEHOLDS, 1, HOUSEHOLDS.length)) employer(n, Employer.Type.HOUSEHOLD, null, 0, rnd.nextDouble() < .7);
        for (String n : Arrays.copyOfRange(CONTRACTORS, 1, CONTRACTORS.length)) employer(n, Employer.Type.CONTRACTOR, null, 0, rnd.nextDouble() < .8);
        for (String n : Arrays.copyOfRange(BUSINESSES, 1, BUSINESSES.length)) employer(n, Employer.Type.BUSINESS, null, 0, rnd.nextDouble() < .85);
    }

    private void employer(String name, Employer.Type type, String areaName, long wallet, boolean verified) {
        Employer e = new Employer(store.nextEmployerId(), name, type, phone());
        Area a = areaName == null ? pick(Area.ALL) : Area.byName(areaName);
        e.setArea(a);
        e.setLocation(jitter(a.lat(), .012), jitter(a.lng(), .012));
        e.setVerified(verified);
        long w = wallet > 0 ? wallet : switch (type) {
            case HOUSEHOLD -> 8_000 + rnd.nextInt(20) * 1000;
            case CONTRACTOR -> 60_000 + rnd.nextInt(80) * 1000;
            case BUSINESS -> 30_000 + rnd.nextInt(50) * 1000;
        };
        e.credit(w);
        store.save(e);
    }

    private void seedWorkers() {
        worker("Ramesh Kumar", "9880012345", List.of(Skill.MASON, Skill.TILE_WORKER, Skill.HELPER), "Koramangala", 11, true, true);
        worker("Lakshmi Devi", "9845012345", List.of(Skill.CLEANER, Skill.COOK), "HSR Layout", 6, false, true);
        worker("Salim Khan", "9900012345", List.of(Skill.ELECTRICIAN, Skill.HELPER), "Whitefield", 8, true, true);

        Skill[] menSkills = {Skill.HELPER, Skill.HELPER, Skill.MASON, Skill.MASON, Skill.PAINTER, Skill.PLUMBER,
                Skill.ELECTRICIAN, Skill.CARPENTER, Skill.TILE_WORKER, Skill.WELDER, Skill.DRIVER, Skill.LOADER,
                Skill.LOADER, Skill.GARDENER, Skill.SECURITY, Skill.DELIVERY, Skill.DELIVERY, Skill.COOK};
        Skill[] womenSkills = {Skill.CLEANER, Skill.CLEANER, Skill.COOK, Skill.HELPER, Skill.GARDENER, Skill.PAINTER};
        for (int i = 0; i < 150; i++) {
            boolean female = rnd.nextDouble() < .3;
            String first = female ? pick(FEMALE) : pick(MALE);
            String last = female && rnd.nextDouble() < .5 ? (rnd.nextBoolean() ? "Devi" : "Bai") : pick(SURNAMES);
            Skill main = female ? pick(womenSkills) : pick(menSkills);
            List<Skill> skills = new ArrayList<>(List.of(main));
            if (rnd.nextDouble() < .55) {
                Skill second = related(main);
                if (second != main) skills.add(second);
            }
            if (main != Skill.HELPER && rnd.nextDouble() < .35 && !skills.contains(Skill.HELPER)) skills.add(Skill.HELPER);
            worker(first + " " + last, phone(), skills, pick(Area.ALL).name(), 1 + rnd.nextInt(18),
                    rnd.nextDouble() < .65, rnd.nextDouble() < .75);
        }
    }

    private void worker(String name, String phone, List<Skill> skills, String areaName, int years,
                        boolean smartphone, boolean verified) {
        Worker w = new Worker(store.nextWorkerId(), name, phone);
        w.getSkills().addAll(skills);
        Area a = Area.byName(areaName);
        w.setArea(a);
        w.setLocation(jitter(a.lat(), .018), jitter(a.lng(), .018));
        w.setYearsExperience(years);
        w.setLanguage(pick(new String[]{"Kannada", "Hindi", "Tamil", "Telugu", "Bengali", "Kannada", "Hindi"}));
        w.setSmartphone(smartphone);
        w.setVerified(verified);
        w.setAvailableToday(DataStore.FEATURED_WORKERS.contains(w.getId()) || rnd.nextDouble() < .45);
        w.setTravelRadiusKm(5 + rnd.nextInt(8));
        if (DataStore.FEATURED_WORKERS.contains(w.getId())) w.setTravelRadiusKm(12);
        w.setJoined(LocalDate.now(ZONE).minusDays(130 + rnd.nextInt(400)));
        store.save(w);
    }

    // ------------------------------------------------------------------ history

    /** Four months of completed, escrow-settled work. Builds ratings, pay scores and passports. */
    private void seedHistory() {
        List<Employer> employers = new ArrayList<>(store.employers());
        Map<String, Double> slowness = new HashMap<>();
        for (Employer e : employers) {
            double s = rnd.nextDouble() < .15 ? .2 + rnd.nextDouble() * .3 : rnd.nextDouble() * .06;
            if (DataStore.FEATURED_EMPLOYERS.contains(e.getId())) s = 0.01;
            slowness.put(e.getId(), s);
        }
        LocalDate today = LocalDate.now(ZONE);
        for (Worker w : store.workers()) {
            double quality = DataStore.FEATURED_WORKERS.contains(w.getId()) ? .92 : .55 + rnd.nextDouble() * .45;
            int jobs = 6 + rnd.nextInt(14) + Math.min(w.getYearsExperience(), 10);
            List<Employer> regulars = new ArrayList<>();
            for (int i = 0; i < 3; i++) regulars.add(nearestRandom(employers, w));
            LocalDate cursor = today.minusDays(125);
            for (int k = 0; k < jobs && cursor.isBefore(today.minusDays(1)); k++) {
                cursor = cursor.plusDays(1 + rnd.nextInt(Math.max(2, 240 / jobs)));
                if (!cursor.isBefore(today)) break;
                Employer e = rnd.nextDouble() < .45 ? pick(regulars) : nearestRandom(employers, w);
                Skill skill = rnd.nextDouble() < .75 ? w.primarySkill() : pick(w.getSkills());
                int days = rnd.nextDouble() < .7 ? 1 : 2 + rnd.nextInt(3);
                if (cursor.plusDays(days).isAfter(today)) days = 1;
                int wage = roundWage(skill.minWage() * (1.0 + rnd.nextDouble() * .3));
                String[] t = pick(TEMPLATES.get(skill));
                Instant posted = cursor.minusDays(1).atTime(18, 0).atZone(ZONE).toInstant();
                Job j = new Job(store.nextJobId(), e.getId(), skill, t[0], t[1], e.getArea(), e.getLat(), e.getLng(),
                        wage, days, 1, cursor, "09:00", false, posted);
                j.incFilled();
                j.setStatus(Job.Status.CLOSED);
                store.save(j);

                Engagement g = new Engagement(store.nextEngagementId(), j.getId(), w.getId(), e.getId(),
                        Engagement.Status.PAID, w.isSmartphone() ? Engagement.Origin.APP : Engagement.Origin.SMS,
                        60 + rnd.nextInt(35), posted.plusSeconds(1800 + rnd.nextInt(7200)));
                g.setAmount(j.totalPay());
                g.setHiredAt(g.getCreatedAt().plusSeconds(1200 + rnd.nextInt(3600)));
                w.incHired();

                if (rnd.nextDouble() > .94 + quality * .06 - .02) {
                    // Worker did not turn up: escrow refunded, reliability hit.
                    g.setStatus(Engagement.Status.NO_SHOW);
                    store.save(g);
                    continue;
                }
                LocalDateTime checkIn = cursor.atTime(8, 30 + rnd.nextInt(30));
                g.setCheckInAt(checkIn.atZone(ZONE).toInstant());
                boolean auto = rnd.nextDouble() < slowness.get(e.getId());
                LocalDateTime paid = auto
                        ? cursor.plusDays(days).atTime(18, 30)
                        : cursor.plusDays(days - 1L).atTime(17, 30 + rnd.nextInt(60) / 2, rnd.nextInt(60));
                g.setPaidAt(paid.atZone(ZONE).toInstant());
                g.setAutoReleased(auto);
                w.incCompleted();
                e.recordRelease(g.getAmount(), !auto);
                int stars = stars(quality);
                g.setRatingByEmployer(stars);
                w.addRating(stars);
                if (stars >= 4) w.endorse(skill);
                if (rnd.nextDouble() < .7) {
                    int es = auto ? 2 + rnd.nextInt(2) : 4 + (rnd.nextDouble() < .6 ? 1 : 0);
                    g.setRatingByWorker(es);
                    e.addRating(es);
                }
                store.save(g);
                w.credit(g.getAmount());
                store.record(new Txn(store.nextTxnId(), Txn.Type.WAGE_CREDIT, w.getId(), g.getAmount(),
                        "Wages from " + e.getName(), g.getId(), g.getPaidAt()));
                if (rnd.nextDouble() < .4) {
                    long amt = w.getWalletBalance() - (rnd.nextInt(4) * 100L);
                    if (amt > 0) {
                        w.debit(amt);
                        store.record(new Txn(store.nextTxnId(), Txn.Type.WITHDRAWAL, w.getId(), -amt,
                                rnd.nextBoolean() ? "Sent to UPI" : "Cash at Dihadi kiosk", null,
                                g.getPaidAt().plusSeconds(3600 * (2 + rnd.nextInt(20)))));
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ today

    private void seedOpenJobs() {
        List<Employer> employers = new ArrayList<>(store.employers());
        LocalDate today = LocalDate.now(ZONE);
        Skill[] demand = {Skill.HELPER, Skill.HELPER, Skill.HELPER, Skill.MASON, Skill.MASON, Skill.PAINTER, Skill.PAINTER,
                Skill.PLUMBER, Skill.ELECTRICIAN, Skill.ELECTRICIAN, Skill.CARPENTER, Skill.TILE_WORKER, Skill.WELDER,
                Skill.CLEANER, Skill.CLEANER, Skill.CLEANER, Skill.COOK, Skill.DRIVER, Skill.LOADER, Skill.LOADER,
                Skill.GARDENER, Skill.SECURITY, Skill.DELIVERY, Skill.DELIVERY};

        // Featured employers get specific, demo-friendly jobs.
        openJob(store.employer("E201").orElseThrow(), Skill.CLEANER, 0, 1, 1, today, "10:00", false, 1.15, "Lunch provided");
        openJob(store.employer("E201").orElseThrow(), Skill.PLUMBER, 1, 1, 1, today.plusDays(1), "11:00", false, 1.1);
        openJob(store.employer("E202").orElseThrow(), Skill.MASON, 1, 6, 4, today, "08:30", true, 1.18, "Lunch provided", "Travel paid");
        openJob(store.employer("E202").orElseThrow(), Skill.ELECTRICIAN, 1, 2, 2, today.plusDays(1), "09:00", false, 1.2, "Tools provided");
        openJob(store.employer("E202").orElseThrow(), Skill.HELPER, 0, 5, 6, today, "08:00", true, 1.12, "Tea & snacks");
        openJob(store.employer("E203").orElseThrow(), Skill.COOK, 1, 1, 2, today.plusDays(1), "06:00", false, 1.25, "Lunch provided");
        openJob(store.employer("E203").orElseThrow(), Skill.CLEANER, 2, 1, 1, today, "15:00", false, 1.05);

        for (int i = 0; i < 85; i++) {
            Employer e = pick(employers.subList(3, employers.size()));
            Skill s = pick(demand);
            int days = rnd.nextDouble() < .6 ? 1 : 2 + rnd.nextInt(5);
            int slots = e.getType() == Employer.Type.HOUSEHOLD ? 1 : 1 + rnd.nextInt(e.getType() == Employer.Type.CONTRACTOR ? 6 : 3);
            int startOffset = rnd.nextDouble() < .55 ? 0 : 1 + rnd.nextInt(4);
            String time = String.format("%02d:%02d", 7 + rnd.nextInt(4), rnd.nextBoolean() ? 0 : 30);
            double wageFactor = 1.0 + rnd.nextDouble() * .38;
            List<String> perks = new ArrayList<>();
            for (String p : PERKS) if (rnd.nextDouble() < .22) perks.add(p);
            openJob(e, s, rnd.nextInt(3), days, slots, today.plusDays(startOffset), time,
                    startOffset == 0 && rnd.nextDouble() < .35, wageFactor, perks.toArray(String[]::new));
        }
    }

    private void openJob(Employer e, Skill s, int template, int days, int slots, LocalDate start, String time,
                         boolean urgent, double wageFactor, String... perks) {
        String[] t = TEMPLATES.get(s)[template % 3];
        Instant posted = Instant.now().minusSeconds(600 + rnd.nextInt(18 * 3600));
        Job j = new Job(store.nextJobId(), e.getId(), s, t[0], t[1], e.getArea(), e.getLat(), e.getLng(),
                roundWage(s.minWage() * wageFactor), days, slots, start, time, urgent, posted);
        j.getPerks().addAll(List.of(perks));
        store.save(j);
    }

    /** Applications, offers, hires and check-ins so every persona has something to act on. */
    private void seedInFlight() {
        List<Job> open = store.jobs().stream().filter(j -> j.getStatus() == Job.Status.OPEN).toList();
        List<Worker> others = store.workers().stream().filter(w -> !DataStore.isFeatured(w.getId())).toList();

        // Random applications from simulated workers, including to featured employers' jobs.
        for (Job j : open) {
            int n = DataStore.FEATURED_EMPLOYERS.contains(j.getEmployerId()) ? 2 + rnd.nextInt(3) : rnd.nextInt(3);
            List<Worker> fit = others.stream().filter(w -> w.getSkills().contains(j.getSkill())).toList();
            for (int i = 0; i < n && !fit.isEmpty(); i++) {
                Worker w = pick(fit);
                try {
                    market.apply(w.getId(), j.getId(), w.isSmartphone() ? Engagement.Origin.APP : Engagement.Origin.SMS);
                } catch (RuntimeException ignored) {
                    // duplicate application, skip
                }
            }
        }

        // BuildRight's mason job: two hired, one already on site.
        Job masonJob = byEmployerAndSkill("E202", Skill.MASON);
        List<Engagement> masonApps = applicants(masonJob);
        for (int i = 0; i < Math.min(2, masonApps.size()); i++) {
            Engagement g = market.hire("E202", masonApps.get(i).getId());
            if (i == 0) market.checkIn(g.getWorkerId(), g.getId());
        }

        // Ramesh: one confirmed job, one application, one offer waiting.
        Job other = open.stream().filter(j -> j.getSkill() == Skill.TILE_WORKER && !DataStore.isFeatured(j.getEmployerId())
                && j.getStatus() == Job.Status.OPEN
                && store.employer(j.getEmployerId()).orElseThrow().getWalletBalance() >= j.totalPay()).findFirst().orElse(null);
        if (other != null) {
            Engagement g = market.apply("W101", other.getId(), Engagement.Origin.APP);
            market.hire(other.getEmployerId(), g.getId());
        }
        market.apply("W101", masonJob.getId(), Engagement.Origin.APP);
        Job helperJob = byEmployerAndSkill("E202", Skill.HELPER);
        market.invite("E202", helperJob.getId(), "W101");

        // Lakshmi (SMS user): an offer from Priya waiting for "HAAN".
        Job clean = byEmployerAndSkill("E201", Skill.CLEANER);
        market.invite("E201", clean.getId(), "W102");

        // Salim: hired and on site for BuildRight's electrical job.
        Job elec = byEmployerAndSkill("E202", Skill.ELECTRICIAN);
        Engagement s = market.apply("W103", elec.getId(), Engagement.Origin.APP);
        market.hire("E202", s.getId());
        market.checkIn("W103", s.getId());

        // Hotel Annapoorna: one cook hired.
        Job cook = byEmployerAndSkill("E203", Skill.COOK);
        List<Engagement> cookApps = applicants(cook);
        if (!cookApps.isEmpty()) market.hire("E203", cookApps.get(0).getId());

        // Welcome SMS history for Lakshmi.
        Worker lakshmi = store.worker("W102").orElseThrow();
        List<SmsMessage> thread = store.smsThread(lakshmi.getPhone());
        thread.add(0, new SmsMessage(false, "DIHADI: Welcome Lakshmi! Send KAAM for jobs near HSR Layout. MADAD for help.",
                Instant.now().minusSeconds(86400 * 30)));
    }

    // ------------------------------------------------------------------ helpers

    private Job byEmployerAndSkill(String employerId, Skill s) {
        return store.jobs().stream()
                .filter(j -> j.getEmployerId().equals(employerId) && j.getSkill() == s && j.getStatus() != Job.Status.CLOSED)
                .findFirst().orElseThrow();
    }

    private List<Engagement> applicants(Job j) {
        return store.engagements().stream()
                .filter(g -> g.getJobId().equals(j.getId()) && g.getStatus() == Engagement.Status.APPLIED)
                .filter(g -> !DataStore.isFeatured(g.getWorkerId()))
                .toList();
    }

    private Employer nearestRandom(List<Employer> employers, Worker w) {
        Employer best = null;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < 6; i++) {
            Employer e = pick(employers);
            // Households hire occasionally; contractors and businesses hire constantly.
            if (e.getType() == Employer.Type.HOUSEHOLD && rnd.nextDouble() < .75) continue;
            double d = Geo.km(w.getLat(), w.getLng(), e.getLat(), e.getLng());
            if (d < bestD) { bestD = d; best = e; }
        }
        return best != null ? best : pick(employers);
    }

    private int stars(double quality) {
        double r = rnd.nextDouble();
        if (r < quality * .75) return 5;
        if (r < quality * .75 + .25) return 4;
        if (r < .97) return 3;
        return 2;
    }

    private Skill related(Skill s) {
        return switch (s) {
            case MASON -> pick(new Skill[]{Skill.TILE_WORKER, Skill.HELPER, Skill.PAINTER});
            case TILE_WORKER -> Skill.MASON;
            case PAINTER -> pick(new Skill[]{Skill.HELPER, Skill.CARPENTER});
            case PLUMBER -> pick(new Skill[]{Skill.ELECTRICIAN, Skill.HELPER});
            case ELECTRICIAN -> pick(new Skill[]{Skill.PLUMBER, Skill.WELDER});
            case CARPENTER -> pick(new Skill[]{Skill.PAINTER, Skill.HELPER});
            case WELDER -> Skill.ELECTRICIAN;
            case CLEANER -> pick(new Skill[]{Skill.COOK, Skill.GARDENER});
            case COOK -> Skill.CLEANER;
            case DRIVER -> pick(new Skill[]{Skill.DELIVERY, Skill.LOADER});
            case LOADER -> pick(new Skill[]{Skill.HELPER, Skill.DRIVER});
            case GARDENER -> Skill.HELPER;
            case SECURITY -> Skill.HELPER;
            case DELIVERY -> pick(new Skill[]{Skill.DRIVER, Skill.LOADER});
            case HELPER -> pick(new Skill[]{Skill.LOADER, Skill.MASON, Skill.PAINTER, Skill.CLEANER});
        };
    }

    private String phone() {
        return (char) ('6' + rnd.nextInt(4)) + String.format("%09d", rnd.nextInt(1_000_000_000));
    }

    private double jitter(double v, double amount) {
        return v + (rnd.nextDouble() - .5) * 2 * amount;
    }

    private static int roundWage(double w) {
        return (int) (Math.round(w / 10.0) * 10);
    }

    private <T> T pick(List<T> list) { return list.get(rnd.nextInt(list.size())); }
    private <T> T pick(T[] arr) { return arr[rnd.nextInt(arr.length)]; }
}
