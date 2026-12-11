package com.redix.redixdb.command;

import java.util.List;

public record CommandResult(Kind kind, String value, long intValue, List<String> arrayValue,
                            List<CommandResult> resultsValue) {

    public enum Kind {
        SIMPLE_STRING,
        ERROR,
        INTEGER,
        BULK_STRING,
        NIL,
        ARRAY,
        ARRAY_OF_RESULTS
    }

    public static CommandResult ok() {
        return simple("OK");
    }

    public static CommandResult simple(String value) {
        return new CommandResult(Kind.SIMPLE_STRING, value, 0L, null, null);
    }

    public static CommandResult error(String message) {
        return new CommandResult(Kind.ERROR, message, 0L, null, null);
    }

    public static CommandResult integer(long value) {
        return new CommandResult(Kind.INTEGER, null, value, null, null);
    }

    public static CommandResult bulk(String value) {
        return new CommandResult(Kind.BULK_STRING, value, 0L, null, null);
    }

    public static CommandResult nil() {
        return new CommandResult(Kind.NIL, null, 0L, null, null);
    }

    public static CommandResult array(List<String> values) {
        return new CommandResult(Kind.ARRAY, null, 0L, List.copyOf(values), null);
    }

    public static CommandResult arrayOfResults(List<CommandResult> results) {
        return new CommandResult(Kind.ARRAY_OF_RESULTS, null, 0L, null, List.copyOf(results));
    }

    public boolean isError() {
        return kind == Kind.ERROR;
    }
}
