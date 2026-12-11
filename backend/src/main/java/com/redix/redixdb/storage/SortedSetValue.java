package com.redix.redixdb.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

public class SortedSetValue {

    private record ScoredMember(String member, double score) {
    }

    private static final Comparator<ScoredMember> ORDER =
            Comparator.comparingDouble(ScoredMember::score).thenComparing(ScoredMember::member);

    private final Map<String, Double> scores = new HashMap<>();
    private final TreeSet<ScoredMember> ordered = new TreeSet<>(ORDER);

    public synchronized long add(Map<String, Double> members) {
        long added = 0L;
        for (Map.Entry<String, Double> entry : members.entrySet()) {
            Double old = scores.get(entry.getKey());
            if (old == null) {
                added++;
            } else {
                ordered.remove(new ScoredMember(entry.getKey(), old));
            }
            scores.put(entry.getKey(), entry.getValue());
            ordered.add(new ScoredMember(entry.getKey(), entry.getValue()));
        }
        return added;
    }

    public synchronized List<String> range(int start, int stop, boolean withScores) {
        List<ScoredMember> all = new ArrayList<>(ordered);
        int[] bounds = RangeSupport.normalize(start, stop, all.size());
        List<String> result = new ArrayList<>();
        if (bounds == null) {
            return result;
        }
        for (int i = bounds[0]; i <= bounds[1]; i++) {
            result.add(all.get(i).member());
            if (withScores) {
                result.add(formatScore(all.get(i).score()));
            }
        }
        return result;
    }

    public synchronized Optional<Double> score(String member) {
        return Optional.ofNullable(scores.get(member));
    }

    public synchronized long remove(List<String> members) {
        long removed = 0L;
        for (String member : members) {
            Double old = scores.remove(member);
            if (old != null) {
                ordered.remove(new ScoredMember(member, old));
                removed++;
            }
        }
        return removed;
    }

    public synchronized Map<String, Double> snapshotScores() {
        return new HashMap<>(scores);
    }

    public synchronized int size() {
        return scores.size();
    }

    public synchronized boolean isEmpty() {
        return scores.isEmpty();
    }

    public static String formatScore(double score) {
        if (score == Math.rint(score) && !Double.isInfinite(score)) {
            return Long.toString((long) score);
        }
        return Double.toString(score);
    }
}
