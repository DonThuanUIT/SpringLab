package com.springlab.labs.transaction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import org.hibernate.annotations.Check;

@Entity
@IdClass(Account.Key.class)
@Table(name = "lab_account")
@Check(constraints = "balance >= 0")
public class Account {
    public static final long DEBIT_ID = 1;
    public static final long CREDIT_ID = 2;
    public static final long INITIAL_BALANCE = 1_000_000;

    @Id
    private Long id;

    @Id
    @Column(name = "sandbox_id", length = 36)
    private String sandboxId;

    public record Key(Long id, String sandboxId) {
    }

    @Column(nullable = false, length = 32)
    private String label;

    @Column(nullable = false)
    private long balance;

    protected Account() {
    }

    public Account(long id, String label, long balance) {
        this(SandboxScope.LOCAL_OWNER, id, label, balance);
    }

    Account(String sandboxId, long id, String label, long balance) {
        this.id = id;
        this.sandboxId = sandboxId;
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
