package com.springlab.labs.transaction;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.springlab.labs.transaction.TransactionResult.Stage.CREDIT_FLUSHED;
import static com.springlab.labs.transaction.TransactionResult.Stage.DEBIT_FLUSHED;
import static com.springlab.labs.transaction.TransactionResult.Stage.INJECTED_FAILURE;

@Service
@Profile("demo | seminar")
class AtomicTransferService {
    private final AccountStore accounts;

    AtomicTransferService(AccountStore accounts) {
        this.accounts = accounts;
    }

    @Transactional
    public void transfer(SandboxScope sandbox, long amount, boolean failAfterDebit, List<TransactionResult.Stage> events) {
        accounts.debitAccount(sandbox).changeBalance(-amount);
        accounts.flush();
        events.add(DEBIT_FLUSHED);
        if (failAfterDebit) {
            events.add(INJECTED_FAILURE);
            // Let the unchecked exception cross the proxy so Spring rolls back the flushed debit.
            throw new InjectedLabFailure();
        }
        accounts.creditAccount(sandbox).changeBalance(amount);
        accounts.flush();
        events.add(CREDIT_FLUSHED);
    }
}
