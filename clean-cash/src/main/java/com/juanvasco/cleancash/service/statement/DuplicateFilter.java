package com.juanvasco.cleancash.service.statement;

import java.util.HashMap;
import java.util.Map;

/**
 * Counts the movements already imported from a statement to skip repeated ones.
 * It counts per fingerprint: if a statement has two identical charges on the same day
 * and only one was imported, the second one is still considered new.
 */
public final class DuplicateFilter {

    private final Map<MovementKey, Integer> remaining = new HashMap<>();

    public DuplicateFilter(Iterable<MovementKey> existing) {
        existing.forEach(key -> remaining.merge(key, 1, Integer::sum));
    }

    public static DuplicateFilter empty() {
        return new DuplicateFilter(java.util.List.of());
    }

    public boolean isDuplicate(MovementKey key) {
        Integer count = remaining.get(key);
        if (count != null && count > 0) {
            remaining.put(key, count - 1);
            return true;
        }
        return false;
    }
}
