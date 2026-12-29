package com.splitease.algo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.splitease.model.Balance;
import com.splitease.model.Expense;
import com.splitease.model.Payment;
import com.splitease.model.SettleTrace;
import com.splitease.model.Settlement;
import com.splitease.model.SettlementPlan;
import com.splitease.model.Share;
import com.splitease.split.Money;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.Test;

/** Greedy method, exact method, and the replay built from them. User ids are 1, 2, 3 ... */
public class SettleTest {

    private static Map<Integer, Long> nets(long... paise) {
        Map<Integer, Long> m = new LinkedHashMap<>();
        for (long p : paise) {
            m.put(m.size() + 1, p);
        }
        return m;
    }

    private static long[] randomNets(Random rnd, int n, int spread) {
        long[] v = new long[n];
        for (int i = 0; i < n - 1; i++) {
            v[i] = 100L * (rnd.nextInt(2 * spread + 1) - spread);
            v[n - 1] -= v[i];
        }
        return v;
    }

    private static void assertSettles(Map<Integer, Long> nets, List<Payment> payments) {
        Map<Integer, Long> left = new HashMap<>(nets);
        for (Payment p : payments) {
            long x = Money.toPaise(p.getAmount());
            assertTrue("payment must be positive", x > 0);
            left.merge(p.getFromUser(), x, Long::sum);
            left.merge(p.getToUser(), -x, Long::sum);
        }
        for (long v : left.values()) {
            assertEquals(0, v);
        }
    }

    /**
     * Independent check: tries every debtor-creditor payment and searches on.
     * An optimal plan can always be ordered so that each payment clears one side.
     */
    private static int bruteForce(long[] v) {
        int first = 0;
        while (first < v.length && v[first] == 0) {
            first++;
        }
        if (first == v.length) {
            return 0;
        }
        int best = Integer.MAX_VALUE;
        for (int j = first + 1; j < v.length; j++) {
            if (Long.signum(v[j]) == -Long.signum(v[first])) {
                long[] next = v.clone();
                next[j] += next[first];       // "first" is cleared completely by j
                next[first] = 0;
                best = Math.min(best, 1 + bruteForce(next));
            }
        }
        return best;
    }

    @Test
    public void exactBeatsGreedyWhereGreedyIsNotMinimal() {
        Map<Integer, Long> nets = nets(-600, -500, 100, -500, 600, 900);
        ExactSettler.Result r = ExactSettler.settle(nets);
        assertEquals(5, r.greedyCount());
        assertEquals(4, r.payments().size());
        assertTrue(r.exactUsed());
        assertTrue(r.provenMinimum());
        assertSettles(nets, r.payments());
    }

    @Test
    public void matchesBruteForceForSmallGroups() {
        Random rnd = new Random(7);
        for (int i = 0; i < 3000; i++) {
            long[] v = randomNets(rnd, 2 + rnd.nextInt(6), 6);
            Map<Integer, Long> nets = nets(v);
            ExactSettler.Result r = ExactSettler.settle(nets);
            assertEquals(Arrays.toString(v), bruteForce(v), r.payments().size());
            assertSettles(nets, r.payments());
        }
    }

    @Test
    public void greedyPlanIsKeptWhenItIsAlreadyMinimal() {
        Map<Integer, Long> nets = nets(300, -100, -200);
        ExactSettler.Result r = ExactSettler.settle(nets);
        assertFalse(r.exactUsed());
        assertTrue(r.provenMinimum());
        assertEquals(3, r.payments().get(0).getFromUser());
    }

    @Test
    public void sixteenPeopleAreSolvedExactlyAndSeventeenFallBack() {
        long[] v = new long[17];
        for (int i = 0; i < 16; i++) {
            v[i] = (i % 2 == 0 ? 1 : -1) * 100L * (i / 2 + 1);
        }
        ExactSettler.Result r = ExactSettler.settle(nets(v));       // the 17th balance is zero
        assertTrue(r.provenMinimum());
        assertEquals(8, r.payments().size());

        v[16] = -700;
        v[0] += 700;
        ExactSettler.Result big = ExactSettler.settle(nets(v));
        assertFalse(big.provenMinimum());
        assertFalse(big.exactUsed());
        assertSettles(nets(v), big.payments());
    }

    @Test
    public void settledGroupNeedsNoPayments() {
        assertTrue(ExactSettler.settle(nets(0, 0, 0)).payments().isEmpty());
        assertTrue(ExactSettler.settle(nets()).payments().isEmpty());
        assertThrows(IllegalStateException.class, () -> ExactSettler.settle(nets(100, -50)));
    }

    // ---------------- replay ----------------

    private static Expense bill(int paidBy, long... shares) {
        Expense e = new Expense();
        e.setPaidBy(paidBy);
        for (int i = 0; i < shares.length; i++) {
            e.getShares().add(new Share(i + 1, "P" + (i + 1), Money.toRupees(shares[i])));
        }
        return e;
    }

    @Test
    public void directDebtsCancelOppositeBillsAndRecordedPayments() {
        Settlement s = new Settlement();
        s.setFromUser(3);
        s.setToUser(1);
        s.setAmount(Money.toRupees(300));
        List<Payment> debts = SettleTracer.directDebts(
                List.of(bill(1, 300, 300, 300), bill(2, 100, 100, 100)), List.of(s));
        assertEquals(2, debts.size());                       // 3 -> 1 is fully paid back
        assertEquals("2>1 2.00", text(debts.get(0)));
        assertEquals("3>2 1.00", text(debts.get(1)));
    }

    private static String text(Payment p) {
        return p.getFromUser() + ">" + p.getToUser() + " " + p.getAmount();
    }

    private static SettlementPlan plan(Map<Integer, Long> nets) {
        SettlementPlan plan = new SettlementPlan();
        nets.forEach((id, n) -> plan.getBalances().add(
                new Balance(id, "P" + id, Money.toRupees(0), Money.toRupees(0), Money.toRupees(n))));
        ExactSettler.Result r = ExactSettler.settle(nets);
        plan.setPayments(r.payments());
        plan.setSimplifiedCount(r.payments().size());
        return plan;
    }

    @Test
    public void replayEndsWithEveryoneAtZero() {
        Random rnd = new Random(11);
        for (int i = 0; i < 300; i++) {
            Map<Integer, Long> nets = nets(randomNets(rnd, 2 + rnd.nextInt(8), 9));
            SettlementPlan plan = plan(nets);
            SettleTrace t = SettleTracer.trace(plan, new ArrayList<>());
            assertEquals(plan.getSimplifiedCount(), t.getSteps().size());
            Map<Integer, Long> left = new HashMap<>(nets);
            for (SettleTrace.Step s : t.getSteps()) {
                left.put(s.getPayment().getFromUser(), Money.toPaise(s.getFromNetAfter()));
                left.put(s.getPayment().getToUser(), Money.toPaise(s.getToNetAfter()));
            }
            assertTrue(left.values().stream().allMatch(v -> v == 0));
        }
    }

    @Test
    public void replayNumbersIndependentCircles() {
        SettleTrace t = SettleTracer.trace(plan(nets(-600, -500, 100, -500, 600, 900, 0)), new ArrayList<>());
        assertEquals(2, t.getCircleCount());
        assertEquals(t.getMembers().get(0).getCircle(), t.getMembers().get(4).getCircle());
        assertEquals(0, t.getMembers().get(6).getCircle());
    }
}
