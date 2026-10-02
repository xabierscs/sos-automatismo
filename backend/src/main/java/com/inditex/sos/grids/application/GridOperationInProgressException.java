package com.inditex.sos.grids.application;

public class GridOperationInProgressException extends RuntimeException {
    public GridOperationInProgressException(String message) { super(message); }
}
