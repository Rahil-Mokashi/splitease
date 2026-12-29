package com.splitease.service;

import com.splitease.dao.SettlementDAO;
import com.splitease.exception.ApiException;
import com.splitease.model.Settlement;
import com.splitease.split.Money;
import java.math.BigDecimal;
import java.util.List;

/** Records real-world payments ("Mark as paid"). */
public class SettlementService {

    /** Anything smaller rounds to Rs 0.00, which is not a payment. */
    private static final BigDecimal HALF_PAISA = new BigDecimal("0.005");

    private final SettlementDAO settlementDAO = new SettlementDAO();
    private final GroupService groupService = new GroupService();

    public List<Settlement> listSettlements(int groupId) {
        groupService.getGroup(groupId);
        return settlementDAO.findByGroup(groupId);
    }

    public Settlement record(int groupId, Settlement s) {
        groupService.getGroup(groupId);
        validate(s);
        groupService.requireMember(groupId, s.getFromUser(), "Payer");
        groupService.requireMember(groupId, s.getToUser(), "Receiver");

        s.setGroupId(groupId);
        int id = settlementDAO.insert(s);
        return settlementDAO.findByGroup(groupId).stream()
                .filter(x -> x.getId() == id).findFirst().orElse(s);
    }

    /** Checks everything that needs no database, and tidies the amount and the note. */
    static void validate(Settlement s) {
        if (s == null) {
            throw ApiException.badRequest("Request body is missing");
        }
        if (s.getFromUser() == s.getToUser()) {
            throw ApiException.badRequest("Payer and receiver must be different people");
        }
        BigDecimal amount = s.getAmount();
        if (amount == null || amount.compareTo(HALF_PAISA) < 0
                || amount.compareTo(ExpenseService.MAX_AMOUNT) > 0) {
            throw ApiException.badRequest("Settlement amount must be between Rs 0.01 and Rs 10,00,000");
        }
        String note = UserService.trim(s.getNote());
        if (note.length() > 150) {
            throw ApiException.badRequest("Note can have at most 150 characters");
        }
        s.setAmount(Money.toRupees(Money.toPaise(amount)));
        s.setNote(note.isEmpty() ? "Settled via SplitEase" : note);
    }
}
