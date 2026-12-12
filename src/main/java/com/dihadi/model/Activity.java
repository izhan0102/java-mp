package com.dihadi.model;

import java.time.Instant;
import java.util.List;

/** An event on the live "labour chowk" feed. {@code actors} lets clients refresh only when they are involved. */
public record Activity(long id, String kind, String icon, String text, List<String> actors, Instant at) {
}
