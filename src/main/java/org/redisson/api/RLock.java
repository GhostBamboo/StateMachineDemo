package org.redisson.api;

public interface RLock {
    boolean tryLock();
    void unlock();
}
