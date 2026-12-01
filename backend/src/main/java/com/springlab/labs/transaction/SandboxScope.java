package com.springlab.labs.transaction;

import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;

final class SandboxScope {
    static final String LOCAL_OWNER = "LOCAL_DEMO";
    static final SandboxScope LOCAL_DEMO = new SandboxScope(LOCAL_OWNER);

    private final String owner;
    private final ReentrantLock lock = new ReentrantLock();

    private SandboxScope(String owner) {
        this.owner = owner;
    }

    static SandboxScope anonymous() {
        return new SandboxScope(UUID.randomUUID().toString());
    }

    String owner() {
        return owner;
    }

    ReentrantLock lock() {
        return lock;
    }
}
