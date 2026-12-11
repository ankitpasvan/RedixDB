package com.redix.redixdb.command;

import java.util.List;

public interface Command {

    String name();

    CommandResult execute(List<String> args);
}
