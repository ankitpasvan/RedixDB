package com.redix.redixdb.command;

import java.util.List;

public class PingCommand implements Command {

    @Override
    public String name() {
        return "PING";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.isEmpty()) {
            return CommandResult.simple("PONG");
        }
        if (args.size() == 1) {
            return CommandResult.bulk(args.get(0));
        }
        return CommandRegistry.wrongArgs(name());
    }
}
