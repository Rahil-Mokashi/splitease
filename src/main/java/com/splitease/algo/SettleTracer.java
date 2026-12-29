package com.splitease.algo;

import com.splitease.model.Balance;
import com.splitease.model.Expense;
import com.splitease.model.Payment;
import com.splitease.model.Settlement;
import com.splitease.model.SettlementPlan;
import com.splitease.model.SettleTrace;
import com.splitease.model.Share;
import com.splitease.split.Money;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Turns bills and a finished plan into the data behind Settle-up Replay. No database access. */
public final class SettleTracer {

    private SettleTracer() { }

    /**
     * Who owes whom WITHOUT simplification: every participant owes the payer of each bill,
     * recorded payments are taken off, and opposite debts between the same two people cancel.
     */
    public static List<Payment> directDebts(List<Expense> expenses, List<Settlement> settlements) {
        // Key {low id, high id}; a positive value means the low id owes the high id
        Map<Integer, Map<Integer, Long>> owed = new TreeMap<>();
        for (Expense e : expenses) {
            for (Share s : e.getShares()) {
                add(owed, s.getUserId(), e.getPaidBy(), Money.toPaise(s.getAmount()));
            }
        }
        for (Settlement s : settlements) {
            add(owed, s.getFromUser(), s.getToUser(), -Money.toPaise(s.getAmount()));
        }
        List<Payment> debts = new ArrayList<>();
        owed.forEach((low, row) -> row.forEach((high, paise) -> {
            if (paise > 0) {
                debts.add(new Payment(low, high, Money.toRupees(paise)));
            } else if (paise < 0) {
                debts.add(new Payment(high, low, Money.toRupees(-paise)));
            }
        }));
        return debts;
    }

    private static void add(Map<Integer, Map<Integer, Long>> owed, int from, int to, long paise) {
        if (from != to) {
            owed.computeIfAbsent(Math.min(from, to), k -> new TreeMap<>())
                .merge(Math.max(from, to), from < to ? paise : -paise, Long::sum);
        }
    }

    public static SettleTrace trace(SettlementPlan plan, List<Payment> before) {
        Map<Integer, Long> net = new HashMap<>();
        for (Balance b : plan.getBalances()) {
            net.put(b.getUserId(), Money.toPaise(b.getNet()));
        }
        Map<Integer, Integer> circleOf = circles(plan.getPayments());

        SettleTrace trace = new SettleTrace();
        trace.setBefore(before);
        trace.setMethod(plan.getMethod());
        trace.setGreedyCount(plan.getGreedyCount());
        trace.setProvenMinimum(plan.isProvenMinimum());
        for (Balance b : plan.getBalances()) {
            trace.getMembers().add(new SettleTrace.Member(b, circleOf.getOrDefault(b.getUserId(), 0)));
        }
        for (Payment p : plan.getPayments()) {
            long paise = Money.toPaise(p.getAmount());
            SettleTrace.Step step = new SettleTrace.Step();
            step.setPayment(p);
            step.setCircle(circleOf.get(p.getFromUser()));
            step.setFromNetAfter(Money.toRupees(net.merge(p.getFromUser(), paise, Long::sum)));
            step.setToNetAfter(Money.toRupees(net.merge(p.getToUser(), -paise, Long::sum)));
            trace.getSteps().add(step);
            trace.setCircleCount(Math.max(trace.getCircleCount(), step.getCircle()));
        }
        return trace;
    }

    /** Numbers the groups of people linked by the plan's payments: 1, 2, 3 ... */
    static Map<Integer, Integer> circles(List<Payment> payments) {
        Map<Integer, Integer> parent = new HashMap<>();     // union-find
        for (Payment p : payments) {
            parent.put(root(parent, p.getFromUser()), root(parent, p.getToUser()));
        }
        Map<Integer, Integer> numberOfRoot = new HashMap<>();
        Map<Integer, Integer> result = new HashMap<>();
        for (Payment p : payments) {
            for (int id : new int[] {p.getFromUser(), p.getToUser()}) {
                int r = root(parent, id);
                numberOfRoot.putIfAbsent(r, numberOfRoot.size() + 1);
                result.put(id, numberOfRoot.get(r));
            }
        }
        return result;
    }

    private static int root(Map<Integer, Integer> parent, int id) {
        int up = parent.getOrDefault(id, id);
        return up == id ? id : root(parent, up);
    }
}
