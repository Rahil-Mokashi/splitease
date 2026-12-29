package com.splitease.service;

import com.splitease.algo.ExactSettler;
import com.splitease.algo.SettleTracer;
import com.splitease.dao.ExpenseDAO;
import com.splitease.dao.GroupDAO;
import com.splitease.dao.SettlementDAO;
import com.splitease.exception.ApiException;
import com.splitease.model.Balance;
import com.splitease.model.Expense;
import com.splitease.model.Group;
import com.splitease.model.Payment;
import com.splitease.model.Settlement;
import com.splitease.model.SettleTrace;
import com.splitease.model.Share;
import com.splitease.model.StatementLine;
import com.splitease.model.SettlementPlan;
import com.splitease.model.User;
import com.splitease.split.Money;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Computes every member's balance and the simplified settle-up plan.
 *
 *   net = (paid for expenses) - (own share of expenses)
 *       + (settlements paid out) - (settlements received)
 */
public class BalanceService {

    private final ExpenseDAO expenseDAO = new ExpenseDAO();
    private final SettlementDAO settlementDAO = new SettlementDAO();
    private final GroupDAO groupDAO = new GroupDAO();

    public SettlementPlan buildPlan(int groupId) {
        Group group = groupDAO.findById(groupId);
        if (group == null) {
            throw ApiException.notFound("Group " + groupId + " not found");
        }
        List<User> members = group.getMembers();
        Map<Integer, String> upiIds = new HashMap<>();
        Map<Integer, Long> paid = expenseDAO.totalPaidByMember(groupId);
        Map<Integer, Long> owed = expenseDAO.totalOwedByMember(groupId);
        Map<Integer, Long> sent = settlementDAO.totalSentByMember(groupId);
        Map<Integer, Long> received = settlementDAO.totalReceivedByMember(groupId);

        SettlementPlan plan = new SettlementPlan();
        Map<Integer, Long> net = new LinkedHashMap<>();
        Map<Integer, String> names = new HashMap<>();
        for (User m : members) {
            int id = m.getId();
            long p = paid.getOrDefault(id, 0L);
            long o = owed.getOrDefault(id, 0L);
            long n = p - o + sent.getOrDefault(id, 0L) - received.getOrDefault(id, 0L);
            net.put(id, n);
            names.put(id, m.getName());
            upiIds.put(id, m.getUpiId());
            plan.getBalances().add(new Balance(id, m.getName(),
                    Money.toRupees(p), Money.toRupees(o), Money.toRupees(n)));
        }

        ExactSettler.Result result = ExactSettler.settle(net);
        plan.setPayments(named(result.payments(), names));
        for (Payment p : plan.getPayments()) {
            p.setUpiLink(UpiLink.build(upiIds.get(p.getToUser()), p.getToName(), p.getAmount(),
                    "SplitEase " + group.getName()));
        }
        plan.setSimplifiedCount(result.payments().size());
        plan.setMethod(result.exactUsed() ? "exact" : "greedy");
        plan.setGreedyCount(result.greedyCount());
        plan.setProvenMinimum(result.provenMinimum());
        plan.setPairwiseCount(directDebts(groupId, names).size());
        plan.setSettled(result.payments().isEmpty());
        return plan;
    }

    /** The plan as a step-by-step replay, starting from the direct debts between members. */
    public SettleTrace trace(int groupId) {
        SettlementPlan plan = buildPlan(groupId);
        Map<Integer, String> names = new HashMap<>();
        plan.getBalances().forEach(b -> names.put(b.getUserId(), b.getUserName()));
        return SettleTracer.trace(plan, directDebts(groupId, names));
    }

    /** Every bill and payment behind one member's balance, oldest first. */
    public List<StatementLine> statement(int groupId, int userId) {
        if (groupDAO.findById(groupId) == null) {
            throw ApiException.notFound("Group " + groupId + " not found");
        }
        if (!groupDAO.isMember(groupId, userId)) {
            throw ApiException.notFound("User " + userId + " is not a member of this group");
        }
        return statementLines(userId, expenseDAO.findByGroup(groupId), settlementDAO.findByGroup(groupId));
    }

    /** The running balance of the last line equals the member's net balance. */
    static List<StatementLine> statementLines(int userId, List<Expense> expenses, List<Settlement> settlements) {
        List<StatementLine> lines = new ArrayList<>();
        for (int i = expenses.size() - 1; i >= 0; i--) {              // the lists arrive newest first
            Expense e = expenses.get(i);
            BigDecimal share = Money.toRupees(0);
            for (Share s : e.getShares()) {
                if (s.getUserId() == userId) {
                    share = share.add(s.getAmount());
                }
            }
            boolean payer = e.getPaidBy() == userId;
            if (payer || share.signum() > 0) {
                lines.add(new StatementLine(e.getExpenseDate(), "BILL", e.getDescription(),
                        payer ? e.getAmount() : Money.toRupees(0), share));
            }
        }
        for (int i = settlements.size() - 1; i >= 0; i--) {
            Settlement s = settlements.get(i);
            if (s.getFromUser() == userId) {
                lines.add(new StatementLine(s.getSettledOn(), "PAYMENT", "Paid " + s.getToName(),
                        s.getAmount(), Money.toRupees(0)));
            } else if (s.getToUser() == userId) {
                lines.add(new StatementLine(s.getSettledOn(), "PAYMENT", "Received from " + s.getFromName(),
                        Money.toRupees(0), s.getAmount()));
            }
        }
        lines.sort(Comparator.comparing(StatementLine::getDate));      // stable: bills before payments
        BigDecimal balance = Money.toRupees(0);
        for (StatementLine line : lines) {
            balance = balance.add(line.getPaid()).subtract(line.getShare());
            line.setBalance(balance);
        }
        return lines;
    }

    private List<Payment> directDebts(int groupId, Map<Integer, String> names) {
        return named(SettleTracer.directDebts(
                expenseDAO.findByGroup(groupId), settlementDAO.findByGroup(groupId)), names);
    }

    private static List<Payment> named(List<Payment> payments, Map<Integer, String> names) {
        for (Payment p : payments) {
            p.setFromName(names.get(p.getFromUser()));
            p.setToName(names.get(p.getToUser()));
        }
        return payments;
    }
}
