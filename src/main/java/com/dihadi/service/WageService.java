package com.dihadi.service;

import com.dihadi.model.Job;
import com.dihadi.model.Skill;
import com.dihadi.store.DataStore;
import org.springframework.stereotype.Service;

/**
 * Fair Wage Guard. Compares an offered daily wage with the legal minimum and
 * with what the local market is currently paying for the same trade.
 */
@Service
public class WageService {

    public enum Verdict { BELOW_MINIMUM, AT_MINIMUM, FAIR, GOOD }

    public record Assessment(Skill skill, int wage, int minimum, int marketAverage,
                             int percentAboveMinimum, int percentVsMarket, Verdict verdict, String message) { }

    private final DataStore store;

    public WageService(DataStore store) {
        this.store = store;
    }

    public int marketAverage(Skill skill) {
        double avg = store.jobs().stream()
                .filter(j -> j.getSkill() == skill)
                .mapToInt(Job::getWage)
                .average()
                .orElse(skill.minWage() * 1.12);
        return (int) Math.round(avg);
    }

    public Assessment assess(Skill skill, int wage) {
        int min = skill.minWage();
        int market = marketAverage(skill);
        int aboveMin = (int) Math.round(100.0 * (wage - min) / min);
        int vsMarket = (int) Math.round(100.0 * (wage - market) / market);
        Verdict verdict;
        String message;
        if (wage < min) {
            verdict = Verdict.BELOW_MINIMUM;
            message = "Below the legal minimum of ₹" + min + "/day for " + skill.label() + ". Dihadi does not allow this.";
        } else if (aboveMin < 5) {
            verdict = Verdict.AT_MINIMUM;
            message = "Legal, but at the minimum. Workers nearby usually get ₹" + market + ".";
        } else if (wage < market * 1.05) {
            verdict = Verdict.FAIR;
            message = "Fair wage. In line with the local market (₹" + market + ").";
        } else {
            verdict = Verdict.GOOD;
            message = "Above market. Expect faster responses from skilled workers.";
        }
        return new Assessment(skill, wage, min, market, aboveMin, vsMarket, verdict, message);
    }
}
