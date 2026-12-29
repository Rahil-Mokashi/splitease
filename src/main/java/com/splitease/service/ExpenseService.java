package com.splitease.service;

import com.splitease.dao.ExpenseDAO;
import com.splitease.dto.ExpenseRequest;
import com.splitease.dto.ParticipantInput;
import com.splitease.exception.ApiException;
import com.splitease.model.Expense;
import com.splitease.split.Money;
import com.splitease.split.SplitFactory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Validates and records expenses. */
public class ExpenseService {

    public static final Set<String> CATEGORIES =
            Set.of("Food", "Travel", "Stay", "Shopping", "Entertainment", "Utilities", "General");
    static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000");   // Rs 10 lakh per bill

    private final ExpenseDAO expenseDAO = new ExpenseDAO();
    private final GroupService groupService = new GroupService();

    public List<Expense> listExpenses(int groupId) {
        groupService.getGroup(groupId);
        return expenseDAO.findByGroup(groupId);
    }

    public Expense addExpense(int groupId, ExpenseRequest req) {
        groupService.getGroup(groupId);                       // 404 if group missing
        Expense e = validate(req);
        e.setGroupId(groupId);
        Map<Integer, Long> shares = splitForGroup(e, req);
        int id = expenseDAO.insert(e, shares);
        return reload(groupId, id);
    }

    /** Same rules as adding a bill. The bill stays in its group. */
    public Expense updateExpense(int expenseId, ExpenseRequest req) {
        int groupId = expenseDAO.groupIdOf(expenseId);
        if (groupId < 0) {
            throw ApiException.notFound("Expense " + expenseId + " not found");
        }
        Expense e = validate(req);
        e.setId(expenseId);
        e.setGroupId(groupId);
        if (!expenseDAO.update(e, splitForGroup(e, req))) {      // deleted by someone else meanwhile
            throw ApiException.notFound("Expense " + expenseId + " not found");
        }
        return reload(groupId, expenseId);
    }

    /** Payer and participants must be group members; then the chosen strategy divides the bill. */
    private Map<Integer, Long> splitForGroup(Expense e, ExpenseRequest req) {
        groupService.requireMember(e.getGroupId(), e.getPaidBy(), "Payer");
        for (ParticipantInput p : req.getParticipants()) {
            groupService.requireMember(e.getGroupId(), p.getUserId(), "Participant");
        }
        // Polymorphism: the factory returns EqualSplit, ExactSplit or PercentSplit
        return SplitFactory.forType(e.getSplitType()).split(Money.toPaise(e.getAmount()), req.getParticipants());
    }

    private Expense reload(int groupId, int id) {
        return expenseDAO.findByGroup(groupId).stream()
                .filter(x -> x.getId() == id).findFirst()
                .orElseThrow(() -> ApiException.serverError("Expense was not saved", null));
    }

    /** Checks everything that needs no database, and returns the cleaned-up expense. */
    static Expense validate(ExpenseRequest req) {
        if (req == null) {
            throw ApiException.badRequest("Request body is missing");
        }

        String desc = UserService.trim(req.getDescription());
        if (desc.isEmpty() || desc.length() > 150) {
            throw ApiException.badRequest("Description is required (max 150 characters)");
        }
        BigDecimal amount = req.getAmount();
        if (amount == null || amount.signum() <= 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw ApiException.badRequest("Amount must be between Rs 0.01 and Rs 10,00,000");
        }
        if (Money.hasMoreThanTwoDecimals(amount)) {
            throw ApiException.badRequest("Amount can have at most 2 decimal places");
        }
        String category = UserService.trim(req.getCategory());
        if (category.isEmpty()) {
            category = "General";
        }
        if (!CATEGORIES.contains(category)) {
            throw ApiException.badRequest("Unknown category: " + category);
        }
        String date = UserService.trim(req.getExpenseDate());
        try {
            date = date.isEmpty() ? LocalDate.now().toString() : LocalDate.parse(date).toString();
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest("Date must be in yyyy-mm-dd format");
        }

        if (req.getParticipants() == null || req.getParticipants().isEmpty()) {
            throw ApiException.badRequest("Select at least one participant");
        }
        if (req.getParticipants().stream().anyMatch(Objects::isNull)) {
            throw ApiException.badRequest("A participant entry is empty");
        }

        Expense e = new Expense();
        e.setDescription(desc);
        e.setAmount(Money.toRupees(Money.toPaise(amount)));
        e.setPaidBy(req.getPaidBy());
        e.setSplitType(SplitFactory.forType(req.getSplitType()).getType());
        e.setCategory(category);
        e.setExpenseDate(date);
        return e;
    }

    public void deleteExpense(int expenseId) {
        if (expenseDAO.delete(expenseId) < 0) {
            throw ApiException.notFound("Expense " + expenseId + " not found");
        }
    }
}
