package com.redix.redixdb.protocol;

import java.io.IOException;

public class RespException extends IOException {

    public RespException(String message) {
        super(message);
    }
}
