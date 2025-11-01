package org.redisson.api;

import java.util.concurrent.TimeUnit;

public interface RSemaphore {
    boolean tryAcquire();
    boolean tryAcquire(long waitTime, TimeUnit unit) throws InterruptedException;
    void release();
    boolean isExists();
    boolean trySetPermits(int permits);
}
