package org.redisson.api;

import java.util.List;

public interface RList<V> {
    boolean add(V v);
    void add(int index, V v);
    V remove(int index);
    int size();
    boolean isEmpty();
    void clear();
}
