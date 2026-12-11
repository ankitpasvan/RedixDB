package com.redix.redixdb.persistence;

import com.redix.redixdb.command.CommandRegistry;
import com.redix.redixdb.protocol.RespException;
import com.redix.redixdb.protocol.RespParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class AofLoader {

    private static final Logger log = LoggerFactory.getLogger(AofLoader.class);

    public int load(Path path, CommandRegistry registry) throws IOException {
        if (!Files.exists(path) || Files.size(path) == 0) {
            return 0;
        }
        RespParser parser = new RespParser();
        int applied = 0;
        try (InputStream input = new BufferedInputStream(Files.newInputStream(path))) {
            List<String> parts;
            while (true) {
                try {
                    parts = parser.parseCommand(input);
                } catch (RespException e) {
                    log.warn("Stopping AOF replay at corrupt tail in {} after {} command(s): {}",
                            path, applied, e.getMessage());
                    break;
                }
                if (parts == null) {
                    break;
                }
                if (!parts.isEmpty()) {
                    registry.dispatch(parts);
                    applied++;
                }
            }
        }
        log.info("AOF replayed {} command(s) from {}", applied, path);
        return applied;
    }
}
