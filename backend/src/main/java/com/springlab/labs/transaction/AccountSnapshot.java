package com.springlab.labs.transaction;

import java.util.List;

record AccountSnapshot(List<Entry> accounts, long total) {
    static AccountSnapshot of(Entry debit, Entry credit) {
        return new AccountSnapshot(List.of(debit, credit), debit.balance() + credit.balance());
    }

    long debitBalance() {
        return accounts.getFirst().balance();
    }

    AccountSnapshot withChanges(long debitDelta, long creditDelta) {
        return of(accounts.getFirst().withChange(debitDelta), accounts.getLast().withChange(creditDelta));
    }

    record Entry(long id, String label, long balance) {
        Entry withChange(long delta) {
            return new Entry(id, label, balance + delta);
        }
    }
}
