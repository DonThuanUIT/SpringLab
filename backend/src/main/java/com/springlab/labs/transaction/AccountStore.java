package com.springlab.labs.transaction;

import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Profile("demo | seminar")
class AccountStore {
    private final EntityManager entityManager;

    AccountStore(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    Account debitAccount(SandboxScope sandbox) {
        return requireAccount(sandbox, Account.DEBIT_ID);
    }

    Account creditAccount(SandboxScope sandbox) {
        return requireAccount(sandbox, Account.CREDIT_ID);
    }

    void flush() {
        entityManager.flush();
    }

    @Transactional
    public void initialize(SandboxScope sandbox) {
        entityManager.persist(new Account(sandbox.owner(), Account.DEBIT_ID, "A", Account.INITIAL_BALANCE));
        entityManager.persist(new Account(sandbox.owner(), Account.CREDIT_ID, "B", Account.INITIAL_BALANCE));
    }

    @Transactional
    public void delete(SandboxScope sandbox) {
        entityManager.createQuery("delete from Account a where a.sandboxId = :owner")
                .setParameter("owner", sandbox.owner()).executeUpdate();
    }

    private Account requireAccount(SandboxScope sandbox, long id) {
        Account account = entityManager.find(Account.class, new Account.Key(id, sandbox.owner()));
        if (account == null) {
            throw new IllegalStateException("Demo account is missing");
        }
        return account;
    }
}
