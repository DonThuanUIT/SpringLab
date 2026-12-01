package com.springlab.labs.transaction;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("demo | seminar")
class AccountSnapshotService {
    private final AccountStore accounts;

    AccountSnapshotService(AccountStore accounts) {
        this.accounts = accounts;
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public AccountSnapshot read(SandboxScope sandbox) {
        return AccountSnapshot.of(accounts.debitAccount(sandbox).snapshot(), accounts.creditAccount(sandbox).snapshot());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reset(SandboxScope sandbox) {
        accounts.debitAccount(sandbox).resetBalance();
        accounts.creditAccount(sandbox).resetBalance();
    }
}
