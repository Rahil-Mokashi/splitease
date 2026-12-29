package com.splitease.split;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.splitease.dto.ParticipantInput;
import com.splitease.exception.ApiException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** The three ways to divide a bill. Participant n gets user id n. */
public class SplitTest {

    private static List<ParticipantInput> people(String... values) {
        List<ParticipantInput> list = new ArrayList<>();
        for (String v : values) {
            list.add(new ParticipantInput(list.size() + 1, v == null ? null : new BigDecimal(v)));
        }
        return list;
    }

    private static List<Long> split(String type, long paise, String... values) {
        Map<Integer, Long> shares = SplitFactory.forType(type).split(paise, people(values));
        return new ArrayList<>(shares.values());
    }

    private static void rejected(String type, long paise, List<ParticipantInput> people) {
        ApiException e = assertThrows(ApiException.class, () -> SplitFactory.forType(type).split(paise, people));
        assertEquals(400, e.getStatus());
    }

    @Test
    public void equalGivesLeftOverPaiseToTheFirstPeople() {
        assertEquals(List.of(3334L, 3333L, 3333L), split("EQUAL", 10000, null, null, null));
    }

    @Test
    public void exactKeepsTheEnteredAmounts() {
        assertEquals(List.of(2550L, 0L, 7450L), split("exact", 10000, "25.5", "0", "74.500"));
    }

    @Test
    public void exactMustMatchTheBill() {
        rejected("EXACT", 10000, people("50", "49.99"));
        rejected("EXACT", 10000, people("100.01", "0"));
        rejected("EXACT", 10000, people("-1", "101"));
        rejected("EXACT", 10000, people("100", null));
    }

    @Test
    public void exactRejectsFractionsOfAPaisa() {
        rejected("EXACT", 1000, people("5.004", "4.996"));
    }

    @Test
    public void percentAddsUpToTheBill() {
        assertEquals(List.of(3334L, 3333L, 3333L), split("PERCENT", 10000, "33.34", "33.33", "33.33"));
        assertEquals(List.of(34L, 34L, 33L), split("PERCENT", 101, "33.34", "33.33", "33.33"));
    }

    @Test
    public void zeroPercentIsNeverCharged() {
        assertEquals(List.of(0L, 51L, 50L), split("PERCENT", 101, "0", "50", "50"));
        assertEquals(List.of(51L, 0L, 50L), split("PERCENT", 101, "50", "0", "50"));
    }

    @Test
    public void percentMustTotalOneHundred() {
        rejected("PERCENT", 10000, people("50", "49.99"));
        rejected("PERCENT", 10000, people("150", "-50"));
        rejected("PERCENT", 10000, people("1e-999999", "100"));
    }

    @Test
    public void badParticipantListsAreRejected() {
        rejected("EQUAL", 100, null);
        rejected("EQUAL", 100, List.of());
        rejected("EQUAL", 100, Collections.singletonList(null));
        rejected("EQUAL", 100, Arrays.asList(new ParticipantInput(1, null), new ParticipantInput(1, null)));
        rejected("EQUAL", 0, people("1"));
    }

    @Test
    public void unknownTypeIsRejected() {
        assertEquals(400, assertThrows(ApiException.class, () -> SplitFactory.forType("HALF")).getStatus());
        assertEquals(400, assertThrows(ApiException.class, () -> SplitFactory.forType(null)).getStatus());
    }
}
