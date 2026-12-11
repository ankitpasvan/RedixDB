package com.redix.redixdb.storage;

final class RangeSupport {

    private RangeSupport() {
    }

    static int[] normalize(int start, int stop, int size) {
        if (size == 0) {
            return null;
        }
        int from = start < 0 ? size + start : start;
        int to = stop < 0 ? size + stop : stop;
        if (from < 0) {
            from = 0;
        }
        if (to >= size) {
            to = size - 1;
        }
        if (from > to || from >= size || to < 0) {
            return null;
        }
        return new int[]{from, to};
    }
}
