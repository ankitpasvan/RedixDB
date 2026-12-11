package com.redix.redixdb;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RedixdbApplicationTests {

    @Test
    void defaultPortIs6379() {
        assertEquals(6379, RedixdbApplication.resolvePort(new String[0]));
    }

    @Test
    void portCanBeGivenAsArgument() {
        assertEquals(16379, RedixdbApplication.resolvePort(new String[]{"16379"}));
    }

    @Test
    void invalidPortIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> RedixdbApplication.resolvePort(new String[]{"abc"}));
        assertThrows(IllegalArgumentException.class,
                () -> RedixdbApplication.resolvePort(new String[]{"70000"}));
    }
}
