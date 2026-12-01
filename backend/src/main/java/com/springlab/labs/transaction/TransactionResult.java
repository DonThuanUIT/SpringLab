package com.springlab.labs.transaction;

import java.util.List;

record TransactionResult(String requestId, Mode mode, boolean failAfterDebit, long amount, Outcome outcome,
                         AccountSnapshot before, AccountSnapshot after, List<Event> events) {
    enum Mode {
        INDEPENDENT, ATOMIC
    }

    enum Outcome {
        PARTIAL_COMMIT, ROLLED_BACK, COMMITTED
    }

    record Event(Stage stage, String description) {
    }

    enum Stage {
        DEBIT_FLUSHED("Thao tác trừ tiền đã flush trong transaction"),
        DEBIT_COMMITTED("Transaction trừ tiền riêng đã commit"),
        CREDIT_FLUSHED("Thao tác cộng tiền đã flush trong transaction"),
        CREDIT_COMMITTED("Transaction cộng tiền riêng đã commit"),
        INJECTED_FAILURE("Lỗi giả lập trước credit"),
        COMMIT_COMPLETED("Các thao tác ghi đã commit"),
        ROLLBACK_COMPLETED("Transaction đã rollback");

        private final String description;

        Stage(String description) {
            this.description = description;
        }

        Event event() {
            return new Event(this, description);
        }
    }
}
