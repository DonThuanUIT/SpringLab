package com.springlab.labs.transaction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Check;

@Entity
@Table(name = "lab_account")
@Check(constraints = "balance >= 0")
public class Account {
    public static final long DEBIT_ID = 1;
    public static final long CREDIT_ID = 2;
    public static final long INITIAL_BALANCE = 1_000_000;

    @Id
    private Long id;

    @Column(nullable = false, length = 32)
    private String label;

    @Column(nullable = false)
    private long balance;

    protected Account() {
    }

    public Account(long id, String label, long balance) {
        this.id = id;
        this.label = label;
        this.balance = balance;
    }

    AccountSnapshot.Entry snapshot() {
        return new AccountSnapshot.Entry(id, label, balance);
    }

    void changeBalance(long delta) {
        balance += delta;
    }

    void resetBalance() {
        balance = INITIAL_BALANCE;
    }
}
