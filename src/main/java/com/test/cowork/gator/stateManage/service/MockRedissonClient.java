package com.test.cowork.gator.stateManage.service;

import org.redisson.api.RList;
import org.redisson.api.RLock;
import org.redisson.api.RSemaphore;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模拟 RedissonClient
 * 仅用于测试，使用内存存储
 */
@Service
public class MockRedissonClient implements RedissonClient {

    private final ConcurrentHashMap<String, Object> store = new ConcurrentHashMap<>();

    @Override
    public RLock getLock(String name) {
        return new RLock() {
            @Override
            public boolean tryLock() {
                return store.putIfAbsent(name, true) == null;
            }

            @Override
            public void unlock() {
                store.remove(name);
            }
        };
    }

    @Override
    public RSemaphore getSemaphore(String name) {
        return new RSemaphore() {
            private int permits = 0;
            private boolean exists = false;

            @Override
            public boolean tryAcquire() {
                if (permits > 0) {
                    permits--;
                    return true;
                }
                return false;
            }

            @Override
            public boolean tryAcquire(long waitTime, java.util.concurrent.TimeUnit unit) throws InterruptedException {
                // 模拟实现，忽略等待时间
                return tryAcquire();
            }

            @Override
            public void release() {
                permits++;
            }

            @Override
            public boolean isExists() {
                return exists;
            }

            @Override
            public boolean trySetPermits(int permits) {
                this.permits = permits;
                this.exists = true;
                return true;
            }
        };
    }

    @Override
    @SuppressWarnings("unchecked")
    public <V> RList<V> getList(String name) {
        return (RList<V>) store.computeIfAbsent(name, k -> new RList<V>() {
            private final List<V> list = new ArrayList<>();

            @Override
            public boolean add(V v) {
                return list.add(v);
            }

            @Override
            public void add(int index, V v) {
                list.add(index, v);
            }

            @Override
            public V remove(int index) {
                return list.remove(index);
            }

            @Override
            public int size() {
                return list.size();
            }

            @Override
            public boolean isEmpty() {
                return list.isEmpty();
            }

            @Override
            public void clear() {
                list.clear();
            }
        });
    }
}
