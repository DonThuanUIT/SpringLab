package com.springlab.labs.transaction;

import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("demo")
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

    private Account requireAccount(SandboxScope sandbox, long id) {
        // The local scope owns both fixed rows. A hosted store will resolve by sandbox and account slot.
        Account account = switch (sandbox) {
            case LOCAL_DEMO -> entityManager.find(Account.class, id);
        };
        if (account == null) {
            throw new IllegalStateException("Demo account is missing");
        }
        return account;
    }
}
