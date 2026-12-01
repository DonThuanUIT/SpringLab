package com.springlab.labs.transaction;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.web.ErrorResponseException;

import static com.springlab.labs.transaction.TransactionResult.Outcome.COMMITTED;
import static com.springlab.labs.transaction.TransactionResult.Outcome.PARTIAL_COMMIT;
import static com.springlab.labs.transaction.TransactionResult.Outcome.ROLLED_BACK;
import static com.springlab.labs.transaction.TransactionResult.Stage.COMMIT_COMPLETED;
import static com.springlab.labs.transaction.TransactionResult.Stage.CREDIT_COMMITTED;
import static com.springlab.labs.transaction.TransactionResult.Stage.DEBIT_COMMITTED;
import static com.springlab.labs.transaction.TransactionResult.Stage.INJECTED_FAILURE;
import static com.springlab.labs.transaction.TransactionResult.Stage.ROLLBACK_COMPLETED;

@Service
@Profile("demo")
class TransactionLab {
    private static final long AMOUNT = 500_000;
    private static final Logger log = LoggerFactory.getLogger(TransactionLab.class);

    private final Map<SandboxScope, ReentrantLock> locks = Map.of(SandboxScope.LOCAL_DEMO, new ReentrantLock());
    private final AccountSnapshotService snapshots;
    private final IndependentWriteService independent;
    private final AtomicTransferService atomic;

    TransactionLab(AccountSnapshotService snapshots, IndependentWriteService independent, AtomicTransferService atomic) {
        this.snapshots = snapshots;
        this.independent = independent;
        this.atomic = atomic;
    }

    AccountSnapshot accounts(SandboxScope sandbox) {
        return withLock(sandbox, () -> snapshots.read(sandbox));
    }

    AccountSnapshot reset(SandboxScope sandbox) {
        return withLock(sandbox, () -> {
            snapshots.reset(sandbox);
            return snapshots.read(sandbox);
        });
    }

    TransactionResult run(SandboxScope sandbox, String requestId, TransactionResult.Mode mode, boolean failAfterDebit) {
        return withLock(sandbox, () -> {
            long started = System.nanoTime();
            AccountSnapshot before = snapshots.read(sandbox);
            if (before.debitBalance() < AMOUNT) {
                throw conflict("insufficient-funds", "Insufficient funds", "Tài khoản A không đủ số dư để chuyển tiền.");
            }

            List<TransactionResult.Stage> events = new ArrayList<>();
            TransactionResult.Outcome outcome = switch (mode) {
                case INDEPENDENT -> runIndependent(sandbox, failAfterDebit, events);
                case ATOMIC -> runAtomic(sandbox, failAfterDebit, events);
            };

            AccountSnapshot after = snapshots.read(sandbox);
            AccountSnapshot expected = switch (outcome) {
                case PARTIAL_COMMIT -> before.withChanges(-AMOUNT, 0);
                case ROLLED_BACK -> before;
                case COMMITTED -> before.withChanges(-AMOUNT, AMOUNT);
            };
            if (!after.equals(expected)) {
                throw new IllegalStateException("Transaction outcome does not match committed account state");
            }

            log.info("requestId={} lab=transaction outcome={} durationMs={}", requestId, outcome,
                    (System.nanoTime() - started) / 1_000_000.0);
            return new TransactionResult(requestId, mode, failAfterDebit, AMOUNT, outcome, before, after,
                    events.stream().map(TransactionResult.Stage::event).toList());
        });
    }

    private TransactionResult.Outcome runIndependent(SandboxScope sandbox, boolean failAfterDebit,
                                                     List<TransactionResult.Stage> events) {
        independent.debit(sandbox, AMOUNT, events);
        // A successful proxy return means the separate debit transaction committed.
        events.add(DEBIT_COMMITTED);
        try {
            if (failAfterDebit) {
                throw new InjectedLabFailure();
            }
        } catch (InjectedLabFailure failure) {
            events.add(INJECTED_FAILURE);
            return PARTIAL_COMMIT;
        }

        independent.credit(sandbox, AMOUNT, events);
        events.add(CREDIT_COMMITTED);
        events.add(COMMIT_COMPLETED);
        return COMMITTED;
    }

    private TransactionResult.Outcome runAtomic(SandboxScope sandbox, boolean failAfterDebit,
                                                List<TransactionResult.Stage> events) {
        try {
            atomic.transfer(sandbox, AMOUNT, failAfterDebit, events);
        } catch (InjectedLabFailure failure) {
            events.add(ROLLBACK_COMPLETED);
            return ROLLED_BACK;
        }
        events.add(COMMIT_COMPLETED);
        return COMMITTED;
    }

    private <T> T withLock(SandboxScope sandbox, Supplier<T> operation) {
        ReentrantLock lock = locks.get(sandbox);
        if (!lock.tryLock()) {
            throw conflict("busy", "Lab busy", "Một thao tác khác đang chạy. Hãy thử lại.");
        }
        try {
            return operation.get();
        } finally {
            lock.unlock();
        }
    }

    private static ErrorResponseException conflict(String kind, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, detail);
        problem.setType(URI.create("urn:springlab:problem:transaction-" + kind));
        problem.setTitle(title);
        return new ErrorResponseException(HttpStatus.CONFLICT, problem, null);
    }
}
