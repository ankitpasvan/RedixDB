package com.redix.redixdb.storage;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface DataStore {

    void set(String key, String value);

    void set(String key, String value, long ttlMillis);

    Optional<String> get(String key);

    boolean delete(String key);

    boolean exists(String key);

    boolean expire(String key, long ttlMillis);

    long ttl(String key);

    long pttl(String key);

    boolean persist(String key);

    int purgeExpired();

    int size();

    void clear();

    long listPush(String key, boolean left, List<String> values);

    List<String> listPop(String key, boolean left, int count);

    List<String> listRange(String key, int start, int stop);

    long listLength(String key);

    long setAdd(String key, List<String> members);

    List<String> setMembers(String key);

    long setRemove(String key, List<String> members);

    boolean setContains(String key, String member);

    long setCard(String key);

    long hashSet(String key, Map<String, String> fields);

    Optional<String> hashGet(String key, String field);

    long hashDelete(String key, List<String> fields);

    Map<String, String> hashGetAll(String key);

    long hashLength(String key);

    long sortedSetAdd(String key, Map<String, Double> members);

    List<String> sortedSetRange(String key, int start, int stop, boolean withScores);

    Optional<Double> sortedSetScore(String key, String member);

    long sortedSetRemove(String key, List<String> members);

    long sortedSetCard(String key);

    void setAt(String key, String value, long expireAtMillis);

    boolean expireAt(String key, long expireAtMillis);

    Map<String, SnapshotEntry> snapshot();

    void restore(Map<String, SnapshotEntry> snapshot);

    void setMaxMemoryBytes(long maxMemoryBytes);

    long getMaxMemoryBytes();

    void setEvictionPolicy(EvictionPolicy policy);

    EvictionPolicy getEvictionPolicy();

    long usedMemoryBytes();

    long evictedKeys();
}
