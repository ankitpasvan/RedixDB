package com.redix.redixdb.pubsub;

import com.redix.redixdb.protocol.RespEncoder;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class PubSubManager {

    private final Map<String, Set<ClientSession>> channels = new ConcurrentHashMap<>();
    private final RespEncoder encoder = new RespEncoder();

    public int subscribe(ClientSession session, String channel) {
        channels.computeIfAbsent(channel, key -> ConcurrentHashMap.newKeySet()).add(session);
        return subscriptionCount(session);
    }

    public int unsubscribe(ClientSession session, String channel) {
        Set<ClientSession> subscribers = channels.get(channel);
        if (subscribers != null) {
            subscribers.remove(session);
            if (subscribers.isEmpty()) {
                channels.remove(channel, subscribers);
            }
        }
        return subscriptionCount(session);
    }

    public void unsubscribeAll(ClientSession session) {
        for (Map.Entry<String, Set<ClientSession>> entry : channels.entrySet()) {
            entry.getValue().remove(session);
            if (entry.getValue().isEmpty()) {
                channels.remove(entry.getKey(), entry.getValue());
            }
        }
    }

    public int publish(String channel, String message) {
        Set<ClientSession> subscribers = channels.get(channel);
        if (subscribers == null || subscribers.isEmpty()) {
            return 0;
        }
        byte[] data = encoder.encodeArray(List.of("message", channel, message));
        int delivered = 0;
        for (ClientSession session : subscribers) {
            session.send(data);
            delivered++;
        }
        return delivered;
    }

    public int subscriptionCount(ClientSession session) {
        int count = 0;
        for (Set<ClientSession> subscribers : channels.values()) {
            if (subscribers.contains(session)) {
                count++;
            }
        }
        return count;
    }

    public int channelCount() {
        return channels.size();
    }
}
