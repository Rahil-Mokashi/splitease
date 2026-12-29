package com.splitease.algo;

import com.splitease.model.Payment;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds the smallest possible number of settle-up payments for normal group sizes.
 *
 * Idea: k people whose balances add up to zero can always settle with k - 1 payments.
 * So if n people can be cut into c separate zero-sum circles, n - c payments are enough,
 * and no plan can do better (the payments of any plan link people into such circles).
 * The fewest payments therefore come from the MOST zero-sum circles.
 *
 * Bitmask DP: best[mask] = most circles that can be closed using the people in mask.
 *   best[mask] = max over i in mask of best[mask without i], plus 1 if mask sums to zero.
 * Time O(2^n * n), memory O(2^n), so it is limited to MAX_EXACT people with a non-zero
 * balance. The general problem is NP-hard; larger groups keep the greedy plan, which is
 * short but not guaranteed to be the shortest.
 */
public final class ExactSettler {

    public static final int MAX_EXACT = 16;

    private ExactSettler() { }

    /** @param provenMinimum true when no plan with fewer payments exists */
    public record Result(List<Payment> payments, int greedyCount, boolean exactUsed, boolean provenMinimum) { }

    public static Result settle(Map<Integer, Long> netBalances) {
        List<Payment> greedy = DebtSimplifier.simplify(netBalances);
        Map<Integer, Long> open = new LinkedHashMap<>();
        netBalances.forEach((id, net) -> {
            if (net != 0) {
                open.put(id, net);
            }
        });
        if (open.size() > MAX_EXACT) {
            return new Result(greedy, greedy.size(), false, false);
        }
        List<Map<Integer, Long>> circles = mostZeroSumCircles(open);
        if (open.size() - circles.size() == greedy.size()) {
            return new Result(greedy, greedy.size(), false, true);      // greedy was already the best
        }
        List<Payment> payments = new ArrayList<>();
        for (Map<Integer, Long> circle : circles) {
            payments.addAll(DebtSimplifier.simplify(circle));
        }
        return new Result(payments, greedy.size(), true, true);
    }

    /** Cuts people with non-zero balances into as many zero-sum circles as possible. */
    static List<Map<Integer, Long>> mostZeroSumCircles(Map<Integer, Long> open) {
        int n = open.size();
        int[] ids = new int[n];
        long[] net = new long[n];
        int k = 0;
        for (Map.Entry<Integer, Long> e : open.entrySet()) {
            ids[k] = e.getKey();
            net[k++] = e.getValue();
        }

        long[] sum = new long[1 << n];
        byte[] best = new byte[1 << n];
        for (int mask = 1; mask < (1 << n); mask++) {
            int low = Integer.numberOfTrailingZeros(mask);
            sum[mask] = sum[mask & (mask - 1)] + net[low];
            best[mask] = best[mask ^ (1 << bestToRemove(mask, best))];
            if (sum[mask] == 0) {
                best[mask]++;
            }
        }

        // Walk back from "everyone": each time the remaining people sum to zero, a new circle starts
        List<Map<Integer, Long>> circles = new ArrayList<>();
        for (int mask = (1 << n) - 1; mask != 0; ) {
            if (sum[mask] == 0) {
                circles.add(new LinkedHashMap<>());
            }
            int i = bestToRemove(mask, best);
            circles.get(circles.size() - 1).put(ids[i], net[i]);
            mask ^= 1 << i;
        }
        return circles;
    }

    private static int bestToRemove(int mask, byte[] best) {
        int choice = Integer.numberOfTrailingZeros(mask);
        for (int rest = mask & (mask - 1); rest != 0; rest &= rest - 1) {
            int i = Integer.numberOfTrailingZeros(rest);
            if (best[mask ^ (1 << i)] > best[mask ^ (1 << choice)]) {
                choice = i;
            }
        }
        return choice;
    }
}
