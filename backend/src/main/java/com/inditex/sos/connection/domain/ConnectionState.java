package com.inditex.sos.connection.domain;

public enum ConnectionState {
    STOPPED,
    STARTING,
    AUTHENTICATING,
    CONNECTED,
    DEGRADED,
    ERROR
}
