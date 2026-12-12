package com.dihadi.model;

import java.time.Instant;

/** A ledger entry. Every rupee movement on the platform is recorded here. */
public record Txn(String id, Type type, String accountId, long amount, String note, String ref, Instant at) {

    public enum Type { TOPUP, ESCROW_LOCK, ESCROW_RELEASE, WAGE_CREDIT, WITHDRAWAL }
}
