package com.inditex.sos.connection.application;

public class OperationInProgressException extends RuntimeException {
    public OperationInProgressException() {
        super("Ya hay una operacion de conexiones en curso");
    }
}
