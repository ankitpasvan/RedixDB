package com.redix.redixdb.storage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class InMemoryDataStore implements DataStore {

    private final ConcurrentHashMap<String, ValueEntry> data = new ConcurrentHashMap<>();
    private volatile long maxMemoryBytes = 0L;
    private volatile EvictionPolicy evictionPolicy = EvictionPolicy.ALLKEYS_LRU;
    private final java.util.concurrent.atomic.AtomicLong evictedKeys =
            new java.util.concurrent.atomic.AtomicLong();

    @Override
    public void set(String key, String value) {
        validateKey(key);
        if (value == null) {
            throw new IllegalArgumentException("value must not be null");
        }
        checkOom(key);
        data.put(key, new ValueEntry(DataType.STRING, value));
        evictIfNeeded(key);
    }

    @Override
    public void set(String key, String value, long ttlMillis) {
        validateKey(key);
        if (value == null) {
            throw new IllegalArgumentException("value must not be null");
        }
        if (ttlMillis <= 0) {
            throw new IllegalArgumentException("ttl must be positive");
        }
        checkOom(key);
        long expireAt = System.currentTimeMillis() + ttlMillis;
        data.put(key, new ValueEntry(DataType.STRING, value, expireAt));
        evictIfNeeded(key);
    }

    @Override
    public Optional<String> get(String key) {
        validateKey(key);
        ValueEntry entry = liveEntry(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.getType() != DataType.STRING) {
            throw new WrongTypeException();
        }
        return Optional.of((String) entry.getValue());
    }

    @Override
    public boolean delete(String key) {
        validateKey(key);
        if (liveEntry(key) == null) {
            return false;
        }
        return data.remove(key) != null;
    }

    @Override
    public boolean exists(String key) {
        validateKey(key);
        return liveEntry(key) != null;
    }

    @Override
    public boolean expire(String key, long ttlMillis) {
        validateKey(key);
        ValueEntry entry = liveEntry(key);
        if (entry == null) {
            return false;
        }
        if (ttlMillis <= 0) {
            data.remove(key, entry);
            return true;
        }
        entry.setExpireAtMillis(System.currentTimeMillis() + ttlMillis);
        return true;
    }

    @Override
    public long ttl(String key) {
        long remaining = pttl(key);
        if (remaining < 0) {
            return remaining;
        }
        return (remaining + 500L) / 1000L;
    }

    @Override
    public long pttl(String key) {
        validateKey(key);
        ValueEntry entry = liveEntry(key);
        if (entry == null) {
            return -2L;
        }
        if (!entry.hasExpiry()) {
            return -1L;
        }
        long remaining = entry.getExpireAtMillis() - System.currentTimeMillis();
        if (remaining <= 0) {
            data.remove(key, entry);
            return -2L;
        }
        return remaining;
    }

    @Override
    public boolean persist(String key) {
        validateKey(key);
        ValueEntry entry = liveEntry(key);
        if (entry == null || !entry.hasExpiry()) {
            return false;
        }
        entry.clearExpiry();
        return true;
    }

    @Override
    public int purgeExpired() {
        long now = System.currentTimeMillis();
        int removed = 0;
        for (Map.Entry<String, ValueEntry> entry : data.entrySet()) {
            if (entry.getValue().isExpired(now) && data.remove(entry.getKey(), entry.getValue())) {
                removed++;
            }
        }
        return removed;
    }

    @Override
    public int size() {
        purgeExpired();
        return data.size();
    }

    @Override
    public void clear() {
        data.clear();
    }

    @Override
    @SuppressWarnings("unchecked")
    public long listPush(String key, boolean left, List<String> values) {
        ValueEntry entry = getOrCreate(key, DataType.LIST, ArrayDeque::new);
        synchronized (entry) {
            Deque<String> list = (Deque<String>) entry.getValue();
            for (String value : values) {
                if (left) {
                    list.addFirst(value);
                } else {
                    list.addLast(value);
                }
            }
            long size = list.size();
            evictIfNeeded(key);
            return size;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<String> listPop(String key, boolean left, int count) {
        ValueEntry entry = typedEntry(key, DataType.LIST);
        if (entry == null) {
            return List.of();
        }
        synchronized (entry) {
            Deque<String> list = (Deque<String>) entry.getValue();
            List<String> result = new ArrayList<>();
            while (!list.isEmpty() && result.size() < count) {
                result.add(left ? list.pollFirst() : list.pollLast());
            }
            if (list.isEmpty()) {
                data.remove(key, entry);
            }
            return result;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<String> listRange(String key, int start, int stop) {
        ValueEntry entry = typedEntry(key, DataType.LIST);
        if (entry == null) {
            return List.of();
        }
        synchronized (entry) {
            List<String> all = new ArrayList<>((Deque<String>) entry.getValue());
            int[] bounds = RangeSupport.normalize(start, stop, all.size());
            if (bounds == null) {
                return List.of();
            }
            return new ArrayList<>(all.subList(bounds[0], bounds[1] + 1));
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public long listLength(String key) {
        ValueEntry entry = typedEntry(key, DataType.LIST);
        if (entry == null) {
            return 0L;
        }
        synchronized (entry) {
            return ((Deque<String>) entry.getValue()).size();
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public long setAdd(String key, List<String> members) {
        ValueEntry entry = getOrCreate(key, DataType.SET, HashSet::new);
        synchronized (entry) {
            Set<String> set = (Set<String>) entry.getValue();
            long added = 0L;
            for (String member : members) {
                if (set.add(member)) {
                    added++;
                }
            }
            evictIfNeeded(key);
            return added;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<String> setMembers(String key) {
        ValueEntry entry = typedEntry(key, DataType.SET);
        if (entry == null) {
            return List.of();
        }
        synchronized (entry) {
            return new ArrayList<>((Set<String>) entry.getValue());
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public long setRemove(String key, List<String> members) {
        ValueEntry entry = typedEntry(key, DataType.SET);
        if (entry == null) {
            return 0L;
        }
        synchronized (entry) {
            Set<String> set = (Set<String>) entry.getValue();
            long removed = 0L;
            for (String member : members) {
                if (set.remove(member)) {
                    removed++;
                }
            }
            if (set.isEmpty()) {
                data.remove(key, entry);
            }
            return removed;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean setContains(String key, String member) {
        ValueEntry entry = typedEntry(key, DataType.SET);
        if (entry == null) {
            return false;
        }
        synchronized (entry) {
            return ((Set<String>) entry.getValue()).contains(member);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public long setCard(String key) {
        ValueEntry entry = typedEntry(key, DataType.SET);
        if (entry == null) {
            return 0L;
        }
        synchronized (entry) {
            return ((Set<String>) entry.getValue()).size();
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public long hashSet(String key, Map<String, String> fields) {
        ValueEntry entry = getOrCreate(key, DataType.HASH, HashMap::new);
        synchronized (entry) {
            Map<String, String> hash = (Map<String, String>) entry.getValue();
            long added = 0L;
            for (Map.Entry<String, String> field : fields.entrySet()) {
                if (!hash.containsKey(field.getKey())) {
                    added++;
                }
                hash.put(field.getKey(), field.getValue());
            }
            evictIfNeeded(key);
            return added;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<String> hashGet(String key, String field) {
        ValueEntry entry = typedEntry(key, DataType.HASH);
        if (entry == null) {
            return Optional.empty();
        }
        synchronized (entry) {
            return Optional.ofNullable(((Map<String, String>) entry.getValue()).get(field));
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public long hashDelete(String key, List<String> fields) {
        ValueEntry entry = typedEntry(key, DataType.HASH);
        if (entry == null) {
            return 0L;
        }
        synchronized (entry) {
            Map<String, String> hash = (Map<String, String>) entry.getValue();
            long removed = 0L;
            for (String field : fields) {
                if (hash.remove(field) != null) {
                    removed++;
                }
            }
            if (hash.isEmpty()) {
                data.remove(key, entry);
            }
            return removed;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, String> hashGetAll(String key) {
        ValueEntry entry = typedEntry(key, DataType.HASH);
        if (entry == null) {
            return Map.of();
        }
        synchronized (entry) {
            return new LinkedHashMap<>((Map<String, String>) entry.getValue());
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public long hashLength(String key) {
        ValueEntry entry = typedEntry(key, DataType.HASH);
        if (entry == null) {
            return 0L;
        }
        synchronized (entry) {
            return ((Map<String, String>) entry.getValue()).size();
        }
    }

    @Override
    public long sortedSetAdd(String key, Map<String, Double> members) {
        ValueEntry entry = getOrCreate(key, DataType.SORTED_SET, SortedSetValue::new);
        long added = ((SortedSetValue) entry.getValue()).add(members);
        evictIfNeeded(key);
        return added;
    }

    @Override
    public List<String> sortedSetRange(String key, int start, int stop, boolean withScores) {
        ValueEntry entry = typedEntry(key, DataType.SORTED_SET);
        if (entry == null) {
            return List.of();
        }
        return ((SortedSetValue) entry.getValue()).range(start, stop, withScores);
    }

    @Override
    public Optional<Double> sortedSetScore(String key, String member) {
        ValueEntry entry = typedEntry(key, DataType.SORTED_SET);
        if (entry == null) {
            return Optional.empty();
        }
        return ((SortedSetValue) entry.getValue()).score(member);
    }

    @Override
    public long sortedSetRemove(String key, List<String> members) {
        ValueEntry entry = typedEntry(key, DataType.SORTED_SET);
        if (entry == null) {
            return 0L;
        }
        SortedSetValue value = (SortedSetValue) entry.getValue();
        long removed = value.remove(members);
        if (value.isEmpty()) {
            data.remove(key, entry);
        }
        return removed;
    }

    @Override
    public long sortedSetCard(String key) {
        ValueEntry entry = typedEntry(key, DataType.SORTED_SET);
        if (entry == null) {
            return 0L;
        }
        return ((SortedSetValue) entry.getValue()).size();
    }

    @Override
    public void setAt(String key, String value, long expireAtMillis) {
        validateKey(key);
        if (value == null) {
            throw new IllegalArgumentException("value must not be null");
        }
        if (expireAtMillis <= System.currentTimeMillis()) {
            data.remove(key);
            return;
        }
        checkOom(key);
        data.put(key, new ValueEntry(DataType.STRING, value, expireAtMillis));
        evictIfNeeded(key);
    }

    @Override
    public boolean expireAt(String key, long expireAtMillis) {
        validateKey(key);
        ValueEntry entry = liveEntry(key);
        if (entry == null) {
            return false;
        }
        if (expireAtMillis <= System.currentTimeMillis()) {
            data.remove(key, entry);
            return true;
        }
        entry.setExpireAtMillis(expireAtMillis);
        return true;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, SnapshotEntry> snapshot() {
        purgeExpired();
        Map<String, SnapshotEntry> copy = new LinkedHashMap<>();
        for (Map.Entry<String, ValueEntry> item : data.entrySet()) {
            ValueEntry entry = item.getValue();
            synchronized (entry) {
                if (entry.isExpired(System.currentTimeMillis())) {
                    continue;
                }
                Object valueCopy = switch (entry.getType()) {
                    case STRING -> entry.getValue();
                    case LIST -> new ArrayList<>((Deque<String>) entry.getValue());
                    case SET -> new HashSet<>((Set<String>) entry.getValue());
                    case HASH -> new LinkedHashMap<>((Map<String, String>) entry.getValue());
                    case SORTED_SET -> ((SortedSetValue) entry.getValue()).snapshotScores();
                };
                copy.put(item.getKey(),
                        new SnapshotEntry(entry.getType(), valueCopy, entry.getExpireAtMillis()));
            }
        }
        return copy;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void restore(Map<String, SnapshotEntry> snapshot) {
        data.clear();
        long now = System.currentTimeMillis();
        for (Map.Entry<String, SnapshotEntry> item : snapshot.entrySet()) {
            SnapshotEntry snap = item.getValue();
            if (snap.expireAtMillis() >= 0 && snap.expireAtMillis() <= now) {
                continue;
            }
            Object value = switch (snap.type()) {
                case STRING -> snap.value();
                case LIST -> new ArrayDeque<>((List<String>) snap.value());
                case SET -> new HashSet<>((Set<String>) snap.value());
                case HASH -> new HashMap<>((Map<String, String>) snap.value());
                case SORTED_SET -> {
                    SortedSetValue sorted = new SortedSetValue();
                    sorted.add((Map<String, Double>) snap.value());
                    yield sorted;
                }
            };
            data.put(item.getKey(), new ValueEntry(snap.type(), value, snap.expireAtMillis()));
        }
    }

    @Override
    public void setMaxMemoryBytes(long maxMemoryBytes) {
        if (maxMemoryBytes < 0) {
            throw new IllegalArgumentException("maxmemory must not be negative");
        }
        this.maxMemoryBytes = maxMemoryBytes;
        evictIfNeeded(null);
    }

    @Override
    public long getMaxMemoryBytes() {
        return maxMemoryBytes;
    }

    @Override
    public void setEvictionPolicy(EvictionPolicy policy) {
        this.evictionPolicy = java.util.Objects.requireNonNull(policy, "policy must not be null");
    }

    @Override
    public EvictionPolicy getEvictionPolicy() {
        return evictionPolicy;
    }

    @Override
    public long usedMemoryBytes() {
        long total = 0L;
        for (Map.Entry<String, ValueEntry> item : data.entrySet()) {
            total += estimateEntryBytes(item.getKey(), item.getValue());
        }
        return total;
    }

    @Override
    public long evictedKeys() {
        return evictedKeys.get();
    }

    private void checkOom(String key) {
        if (evictionPolicy == EvictionPolicy.NOEVICTION
                && maxMemoryBytes > 0
                && !data.containsKey(key)
                && usedMemoryBytes() >= maxMemoryBytes) {
            throw new IllegalStateException(
                    "OOM command not allowed when used memory > 'maxmemory'.");
        }
    }

    private void evictIfNeeded(String protectedKey) {
        if (maxMemoryBytes <= 0 || evictionPolicy == EvictionPolicy.NOEVICTION) {
            return;
        }
        while (usedMemoryBytes() > maxMemoryBytes && data.size() > 1) {
            String victim = pickVictim(protectedKey);
            if (victim == null) {
                return;
            }
            if (data.remove(victim) != null) {
                evictedKeys.incrementAndGet();
            }
        }
    }

    private String pickVictim(String protectedKey) {
        String victim = null;
        ValueEntry victimEntry = null;
        for (Map.Entry<String, ValueEntry> item : data.entrySet()) {
            if (item.getKey().equals(protectedKey)) {
                continue;
            }
            ValueEntry entry = item.getValue();
            if (victimEntry == null || isBetterVictim(entry, victimEntry)) {
                victim = item.getKey();
                victimEntry = entry;
            }
        }
        return victim;
    }

    private boolean isBetterVictim(ValueEntry candidate, ValueEntry current) {
        if (evictionPolicy == EvictionPolicy.ALLKEYS_LFU) {
            if (candidate.getAccessCount() != current.getAccessCount()) {
                return candidate.getAccessCount() < current.getAccessCount();
            }
        }
        return candidate.getLastAccessMillis() < current.getLastAccessMillis();
    }

    @SuppressWarnings("unchecked")
    private long estimateEntryBytes(String key, ValueEntry entry) {
        long total = 64L + key.length() * 2L;
        Object value = entry.getValue();
        try {
        total += switch (entry.getType()) {
            case STRING -> ((String) value).length() * 2L;
            case LIST -> ((Deque<String>) value).stream().mapToLong(v -> 32L + v.length() * 2L).sum();
            case SET -> ((Set<String>) value).stream().mapToLong(v -> 32L + v.length() * 2L).sum();
            case HASH -> ((Map<String, String>) value).entrySet().stream()
                    .mapToLong(e -> 48L + (e.getKey().length() + e.getValue().length()) * 2L).sum();
            case SORTED_SET -> ((SortedSetValue) value).snapshotScores().keySet().stream()
                    .mapToLong(v -> 64L + v.length() * 2L).sum();
        };
        } catch (RuntimeException concurrentChange) {
            total += 128L;
        }
        return total;
    }

    private ValueEntry getOrCreate(String key, DataType type, Supplier<Object> supplier) {
        validateKey(key);
        while (true) {
            ValueEntry existing = liveEntry(key);
            if (existing != null) {
                if (existing.getType() != type) {
                    throw new WrongTypeException();
                }
                return existing;
            }
            checkOom(key);
            ValueEntry created = new ValueEntry(type, supplier.get());
            ValueEntry raced = data.putIfAbsent(key, created);
            if (raced == null) {
                return created;
            }
        }
    }

    private ValueEntry typedEntry(String key, DataType type) {
        validateKey(key);
        ValueEntry entry = liveEntry(key);
        if (entry == null) {
            return null;
        }
        if (entry.getType() != type) {
            throw new WrongTypeException();
        }
        return entry;
    }

    private ValueEntry liveEntry(String key) {
        ValueEntry entry = data.get(key);
        if (entry == null) {
            return null;
        }
        if (entry.isExpired(System.currentTimeMillis())) {
            data.remove(key, entry);
            return null;
        }
        entry.touch();
        return entry;
    }

    private void validateKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
    }
}
