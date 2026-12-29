package com.splitease.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.splitease.dto.ExpenseRequest;
import com.splitease.dto.ParticipantInput;
import com.splitease.exception.ApiException;
import com.splitease.model.Expense;
import com.splitease.model.Settlement;
import com.splitease.model.Share;
import com.splitease.model.StatementLine;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import org.junit.Test;

/** Input checks that run before the database is touched, and CSV escaping. */
public class ValidationTest {

    private static ExpenseRequest bill() {
        ExpenseRequest r = new ExpenseRequest();
        r.setDescription("  Dinner ");
        r.setAmount(new BigDecimal("101.5"));
        r.setPaidBy(1);
        r.setSplitType("equal");
        r.setExpenseDate("2026-10-03");
        r.setParticipants(List.of(new ParticipantInput(1, null)));
        return r;
    }

    private static void badBill(Consumer<ExpenseRequest> change) {
        ExpenseRequest r = bill();
        change.accept(r);
        assertEquals(400, assertThrows(ApiException.class, () -> ExpenseService.validate(r)).getStatus());
    }

    private static Settlement payment(String amount, String note) {
        Settlement s = new Settlement();
        s.setFromUser(1);
        s.setToUser(2);
        s.setAmount(amount == null ? null : new BigDecimal(amount));
        s.setNote(note);
        return s;
    }

    private static void badPayment(Settlement s) {
        assertEquals(400, assertThrows(ApiException.class, () -> SettlementService.validate(s)).getStatus());
    }

    @Test
    public void goodBillIsCleanedUp() {
        Expense e = ExpenseService.validate(bill());
        assertEquals("Dinner", e.getDescription());
        assertEquals("101.50", e.getAmount().toString());
        assertEquals("EQUAL", e.getSplitType());
        assertEquals("General", e.getCategory());
    }

    @Test
    public void badBillsAreRejected() {
        badBill(r -> r.setDescription(" "));
        badBill(r -> r.setDescription("x".repeat(151)));
        badBill(r -> r.setAmount(null));
        badBill(r -> r.setAmount(new BigDecimal("0")));
        badBill(r -> r.setAmount(new BigDecimal("1.005")));
        badBill(r -> r.setAmount(new BigDecimal("1000000.01")));
        badBill(r -> r.setCategory("Bribes"));
        badBill(r -> r.setExpenseDate("03/10/2026"));
        badBill(r -> r.setSplitType("HALF"));
        badBill(r -> r.setParticipants(null));
        badBill(r -> r.setParticipants(Collections.singletonList(null)));
    }

    @Test
    public void settlementAmountIsRoundedToPaise() {
        Settlement s = payment("0.005", null);
        SettlementService.validate(s);
        assertEquals("0.01", s.getAmount().toString());
        assertEquals("Settled via SplitEase", s.getNote());
    }

    @Test
    public void badSettlementsAreRejected() {
        badPayment(null);
        badPayment(payment(null, null));
        badPayment(payment("0.001", null));
        badPayment(payment("-5", null));
        badPayment(payment("1000000.01", null));
        badPayment(payment("5", "x".repeat(151)));
        Settlement self = payment("5", null);
        self.setToUser(1);
        badPayment(self);
    }

    @Test
    public void statementEndsAtTheNetBalance() {
        Expense dinner = new Expense();
        dinner.setDescription("Dinner");
        dinner.setAmount(new BigDecimal("90.00"));
        dinner.setPaidBy(1);
        dinner.setExpenseDate("2026-10-03");
        dinner.getShares().add(new Share(1, "A", new BigDecimal("45.00")));
        dinner.getShares().add(new Share(2, "B", new BigDecimal("45.00")));
        Expense cab = new Expense();
        cab.setDescription("Cab");
        cab.setAmount(new BigDecimal("30.00"));
        cab.setPaidBy(2);
        cab.setExpenseDate("2026-10-01");
        cab.getShares().add(new Share(1, "A", new BigDecimal("30.00")));
        Settlement s = payment("10.00", null);
        s.setFromUser(2);
        s.setToUser(1);
        s.setFromName("B");
        s.setSettledOn("2026-10-02");

        List<StatementLine> lines = BalanceService.statementLines(1, List.of(dinner, cab), List.of(s));
        assertEquals(List.of("Cab", "Received from B", "Dinner"),
                lines.stream().map(StatementLine::getDescription).toList());
        assertEquals(List.of("-30.00", "-40.00", "5.00"),
                lines.stream().map(l -> l.getBalance().toString()).toList());
        assertEquals(0, BalanceService.statementLines(3, List.of(dinner, cab), List.of(s)).size());
    }

    @Test
    public void csvTextIsQuotedAndCannotBecomeAFormula() {
        assertEquals("", ExportService.csv(null));
        assertEquals("Dinner", ExportService.csv("Dinner"));
        assertEquals("\"Flat 4B, Wakad\"", ExportService.csv("Flat 4B, Wakad"));
        assertEquals("\"two\nlines\"", ExportService.csv("two\nlines"));
        assertEquals("\"say \"\"hi\"\"\"", ExportService.csv("say \"hi\""));
        assertEquals("'=1+1", ExportService.csv("=1+1"));
        assertEquals("'@SUM", ExportService.csv("@SUM"));
        assertEquals("\"'-2,3\"", ExportService.csv("-2,3"));
    }
}
