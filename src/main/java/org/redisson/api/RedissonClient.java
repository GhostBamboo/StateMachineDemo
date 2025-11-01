package org.redisson.api;

public interface RedissonClient {
    // 模拟 RedissonClient 接口
    RLock getLock(String name);
    RSemaphore getSemaphore(String name);
    <V> RList<V> getList(String name);
}
