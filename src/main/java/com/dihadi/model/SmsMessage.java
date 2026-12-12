package com.dihadi.model;

import java.time.Instant;

public record SmsMessage(boolean inbound, String text, Instant at) {
}
