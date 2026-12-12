package com.dihadi.model;

import java.util.List;

/** A neighbourhood in the simulated city (Bengaluru), with approximate coordinates. */
public record Area(String name, double lat, double lng) {

    public static final List<Area> ALL = List.of(
            new Area("Yelahanka", 13.1007, 77.5963),
            new Area("Hebbal", 13.0358, 77.5970),
            new Area("Malleshwaram", 13.0031, 77.5643),
            new Area("Rajajinagar", 12.9915, 77.5525),
            new Area("Shivajinagar", 12.9857, 77.6057),
            new Area("Indiranagar", 12.9719, 77.6412),
            new Area("KR Puram", 13.0076, 77.6950),
            new Area("Whitefield", 12.9698, 77.7500),
            new Area("Marathahalli", 12.9569, 77.7011),
            new Area("Bellandur", 12.9304, 77.6784),
            new Area("Koramangala", 12.9352, 77.6245),
            new Area("HSR Layout", 12.9116, 77.6474),
            new Area("BTM Layout", 12.9166, 77.6101),
            new Area("Jayanagar", 12.9250, 77.5938),
            new Area("Banashankari", 12.9255, 77.5468),
            new Area("Electronic City", 12.8452, 77.6602),
            new Area("Kengeri", 12.9081, 77.4826),
            new Area("Peenya", 13.0285, 77.5197)
    );

    public static Area byName(String name) {
        if (name == null) return null;
        String n = name.trim().toLowerCase().replace(" ", "");
        for (Area a : ALL) {
            String an = a.name.toLowerCase().replace(" ", "");
            if (an.equals(n) || (n.length() >= 3 && an.startsWith(n))) return a;
        }
        return null;
    }
}
