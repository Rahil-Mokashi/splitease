package com.splitease.model;

import java.util.ArrayList;
import java.util.List;

/** Response of GET /api/groups/{id}/balances : balances + the simplified "settle up" plan. */
public class SettlementPlan {

    private List<Balance> balances = new ArrayList<>();
    private List<Payment> payments = new ArrayList<>();
    /** Payments needed if every pairwise debt were paid directly (before simplification). */
    private int pairwiseCount;
    /** Payments needed after simplification (always &lt;= members - 1). */
    private int simplifiedCount;
    private boolean settled;
    /** "greedy" or "exact": which algorithm produced the payments shown. */
    private String method;
    /** Payments the greedy method alone would need. */
    private int greedyCount;
    /** True when no plan with fewer payments exists. */
    private boolean provenMinimum;

    public SettlementPlan() { }

    public List<Balance> getBalances() { return balances; }
    public void setBalances(List<Balance> balances) { this.balances = balances; }

    public List<Payment> getPayments() { return payments; }
    public void setPayments(List<Payment> payments) { this.payments = payments; }

    public int getPairwiseCount() { return pairwiseCount; }
    public void setPairwiseCount(int pairwiseCount) { this.pairwiseCount = pairwiseCount; }

    public int getSimplifiedCount() { return simplifiedCount; }
    public void setSimplifiedCount(int simplifiedCount) { this.simplifiedCount = simplifiedCount; }

    public boolean isSettled() { return settled; }
    public void setSettled(boolean settled) { this.settled = settled; }

    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }

    public int getGreedyCount() { return greedyCount; }
    public void setGreedyCount(int greedyCount) { this.greedyCount = greedyCount; }

    public boolean isProvenMinimum() { return provenMinimum; }
    public void setProvenMinimum(boolean provenMinimum) { this.provenMinimum = provenMinimum; }
}
