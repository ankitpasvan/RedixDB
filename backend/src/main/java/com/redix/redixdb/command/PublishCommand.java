package com.redix.redixdb.command;

import com.redix.redixdb.pubsub.PubSubManager;

import java.util.List;
import java.util.Objects;

public class PublishCommand implements Command {

    private final PubSubManager pubSubManager;

    public PublishCommand(PubSubManager pubSubManager) {
        this.pubSubManager = Objects.requireNonNull(pubSubManager, "pubSubManager must not be null");
    }

    @Override
    public String name() {
        return "PUBLISH";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 2) {
            return CommandRegistry.wrongArgs(name());
        }
        return CommandResult.integer(pubSubManager.publish(args.get(0), args.get(1)));
    }
}
