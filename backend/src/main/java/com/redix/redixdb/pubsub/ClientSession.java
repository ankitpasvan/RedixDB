package com.redix.redixdb.pubsub;

public interface ClientSession {

    void send(byte[] data);

    String id();
}
