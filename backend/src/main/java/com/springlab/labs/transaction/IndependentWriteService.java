package com.springlab.labs.transaction;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.springlab.labs.transaction.TransactionResult.Stage.CREDIT_FLUSHED;
import static com.springlab.labs.transaction.TransactionResult.Stage.DEBIT_FLUSHED;

@Service
@Profile("demo | seminar")
class IndependentWriteService {
    private final AccountStore accounts;

    IndependentWriteService(AccountStore accounts) {
        this.accounts = accounts;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void debit(SandboxScope sandbox, long amount, List<TransactionResult.Stage> events) {
        accounts.debitAccount(sandbox).changeBalance(-amount);
        accounts.flush();
        events.add(DEBIT_FLUSHED);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void credit(SandboxScope sandbox, long amount, List<TransactionResult.Stage> events) {
        accounts.creditAccount(sandbox).changeBalance(amount);
        accounts.flush();
        events.add(CREDIT_FLUSHED);
    }
}
