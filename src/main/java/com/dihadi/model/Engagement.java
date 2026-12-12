package com.dihadi.model;

import java.time.Instant;

/**
 * The link between one worker and one job, from first contact to payment.
 *
 * <pre>
 *  APPLIED ──hire──▶ HIRED ──check-in──▶ WORKING ──release──▶ PAID
 *  OFFERED ──accept─┘
 *  APPLIED/OFFERED ──▶ REJECTED / DECLINED / WITHDRAWN
 *  HIRED ──▶ NO_SHOW (escrow refunded to employer)
 * </pre>
 * Wages move into escrow on HIRED and out to the worker on PAID.
 */
public class Engagement {

    public enum Status { APPLIED, OFFERED, HIRED, WORKING, PAID, REJECTED, DECLINED, WITHDRAWN, NO_SHOW }
    public enum Origin { APP, SMS, INVITE }

    private final String id;
    private final String jobId;
    private final String workerId;
    private final String employerId;
    private final Origin origin;
    private final int matchScore;
    private final Instant createdAt;
    private Status status;
    private long amount;
    private Instant hiredAt;
    private Instant checkInAt;
    private Instant paidAt;
    private boolean autoReleased;
    private Integer ratingByEmployer;
    private Integer ratingByWorker;

    public Engagement(String id, String jobId, String workerId, String employerId,
                      Status status, Origin origin, int matchScore, Instant createdAt) {
        this.id = id;
        this.jobId = jobId;
        this.workerId = workerId;
        this.employerId = employerId;
        this.status = status;
        this.origin = origin;
        this.matchScore = matchScore;
        this.createdAt = createdAt;
    }

    public boolean isActive() {
        return status == Status.HIRED || status == Status.WORKING;
    }

    public boolean isPending() {
        return status == Status.APPLIED || status == Status.OFFERED;
    }

    public String getId() { return id; }
    public String getJobId() { return jobId; }
    public String getWorkerId() { return workerId; }
    public String getEmployerId() { return employerId; }
    public Origin getOrigin() { return origin; }
    public int getMatchScore() { return matchScore; }
    public Instant getCreatedAt() { return createdAt; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public long getAmount() { return amount; }
    public void setAmount(long amount) { this.amount = amount; }
    public Instant getHiredAt() { return hiredAt; }
    public void setHiredAt(Instant t) { this.hiredAt = t; }
    public Instant getCheckInAt() { return checkInAt; }
    public void setCheckInAt(Instant t) { this.checkInAt = t; }
    public Instant getPaidAt() { return paidAt; }
    public void setPaidAt(Instant t) { this.paidAt = t; }
    public boolean isAutoReleased() { return autoReleased; }
    public void setAutoReleased(boolean a) { this.autoReleased = a; }
    public Integer getRatingByEmployer() { return ratingByEmployer; }
    public void setRatingByEmployer(Integer r) { this.ratingByEmployer = r; }
    public Integer getRatingByWorker() { return ratingByWorker; }
    public void setRatingByWorker(Integer r) { this.ratingByWorker = r; }
}
