package com.splitease.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Response of GET /api/groups/{id}/settle-trace : everything Settle-up Replay draws.
 * before = the direct debts taken from the bills; steps = the settle-up plan, one payment at a time.
 */
public class SettleTrace {

    private List<Member> members = new ArrayList<>();
    private List<Payment> before = new ArrayList<>();
    private List<Step> steps = new ArrayList<>();
    private int circleCount;
    private String method;
    private int greedyCount;
    private boolean provenMinimum;

    public List<Member> getMembers() { return members; }
    public void setMembers(List<Member> members) { this.members = members; }

    public List<Payment> getBefore() { return before; }
    public void setBefore(List<Payment> before) { this.before = before; }

    public List<Step> getSteps() { return steps; }
    public void setSteps(List<Step> steps) { this.steps = steps; }

    public int getCircleCount() { return circleCount; }
    public void setCircleCount(int circleCount) { this.circleCount = circleCount; }

    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }

    public int getGreedyCount() { return greedyCount; }
    public void setGreedyCount(int greedyCount) { this.greedyCount = greedyCount; }

    public boolean isProvenMinimum() { return provenMinimum; }
    public void setProvenMinimum(boolean provenMinimum) { this.provenMinimum = provenMinimum; }

    /** A member with the opening balance. circle is 0 for someone who has nothing to settle. */
    public static class Member extends Balance {

        private int circle;

        public Member() { }

        public Member(Balance b, int circle) {
            super(b.getUserId(), b.getUserName(), b.getPaid(), b.getOwed(), b.getNet());
            this.circle = circle;
        }

        public int getCircle() { return circle; }
        public void setCircle(int circle) { this.circle = circle; }
    }

    /** One payment and the balances of the two people right after it. */
    public static class Step {

        private Payment payment;
        private int circle;
        private BigDecimal fromNetAfter;
        private BigDecimal toNetAfter;

        public Payment getPayment() { return payment; }
        public void setPayment(Payment payment) { this.payment = payment; }

        public int getCircle() { return circle; }
        public void setCircle(int circle) { this.circle = circle; }

        public BigDecimal getFromNetAfter() { return fromNetAfter; }
        public void setFromNetAfter(BigDecimal v) { this.fromNetAfter = v; }

        public BigDecimal getToNetAfter() { return toNetAfter; }
        public void setToNetAfter(BigDecimal v) { this.toNetAfter = v; }
    }
}
