package com.splitease.model;

import java.math.BigDecimal;

/** One bill or payment that changed a member's balance, with the balance right after it. */
public class StatementLine {

    private String date;
    private String kind;            // BILL or PAYMENT
    private String description;
    private BigDecimal paid;        // what the member put in
    private BigDecimal share;       // what was used by (or handed to) the member
    private BigDecimal balance;     // running total of paid - share

    public StatementLine() { }

    public StatementLine(String date, String kind, String description, BigDecimal paid, BigDecimal share) {
        this.date = date;
        this.kind = kind;
        this.description = description;
        this.paid = paid;
        this.share = share;
    }

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getPaid() { return paid; }
    public void setPaid(BigDecimal paid) { this.paid = paid; }

    public BigDecimal getShare() { return share; }
    public void setShare(BigDecimal share) { this.share = share; }

    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }
}
