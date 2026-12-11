package com.redix.redixdb.storage;

public class WrongTypeException extends RuntimeException {

    public WrongTypeException() {
        super("WRONGTYPE Operation against a key holding the wrong kind of value");
    }
}
