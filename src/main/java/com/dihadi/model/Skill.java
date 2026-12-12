package com.dihadi.model;

/**
 * Trades supported on the platform. The minimum daily wage is a simulated
 * state notification (INR per 8-hour day) used by the Fair Wage Guard.
 */
public enum Skill {
    HELPER("Helper / Labour", "हेल्पर", "🦺", 600),
    MASON("Mason", "मिस्त्री", "🧱", 900),
    PAINTER("Painter", "पेंटर", "🖌️", 800),
    PLUMBER("Plumber", "प्लंबर", "🔧", 950),
    ELECTRICIAN("Electrician", "बिजली मिस्त्री", "💡", 1000),
    CARPENTER("Carpenter", "बढ़ई", "🪚", 950),
    TILE_WORKER("Tile Worker", "टाइल मिस्त्री", "◻️", 900),
    WELDER("Welder", "वेल्डर", "🔥", 1000),
    CLEANER("Housekeeping", "सफ़ाई कर्मी", "🧹", 600),
    COOK("Cook", "रसोइया", "🍳", 750),
    DRIVER("Driver", "ड्राइवर", "🚚", 850),
    LOADER("Loader", "लोडर", "📦", 620),
    GARDENER("Gardener", "माली", "🌱", 620),
    SECURITY("Security Guard", "चौकीदार", "🛡️", 700),
    DELIVERY("Delivery", "डिलीवरी", "🛵", 700);

    private final String label;
    private final String hindi;
    private final String icon;
    private final int minWage;

    Skill(String label, String hindi, String icon, int minWage) {
        this.label = label;
        this.hindi = hindi;
        this.icon = icon;
        this.minWage = minWage;
    }

    public String label() { return label; }
    public String hindi() { return hindi; }
    public String icon() { return icon; }
    public int minWage() { return minWage; }

    /** Lenient lookup used by the SMS gateway: accepts code, label or Hindi word. */
    public static Skill parse(String text) {
        if (text == null) return null;
        String t = text.trim().toUpperCase().replace(' ', '_');
        for (Skill s : values()) {
            if (s.name().equals(t) || s.name().startsWith(t) && t.length() >= 3) return s;
            if (s.label.toUpperCase().replace(' ', '_').startsWith(t) && t.length() >= 3) return s;
            if (s.hindi.equals(text.trim())) return s;
        }
        return switch (t) {
            case "MISTRI", "RAJ_MISTRI" -> MASON;
            case "LABOUR", "LABOR", "MAZDOOR", "COOLIE" -> HELPER;
            case "BIJLI", "WIREMAN" -> ELECTRICIAN;
            case "BADHAI" -> CARPENTER;
            case "MAID", "SAFAI", "HOUSEKEEPING" -> CLEANER;
            case "MALI" -> GARDENER;
            case "GUARD", "CHOWKIDAR" -> SECURITY;
            case "TILE", "TILES" -> TILE_WORKER;
            default -> null;
        };
    }
}
