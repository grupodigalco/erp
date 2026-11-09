package com.digalco.erp.shared.domain.exception;

public final class InvalidProductSkuException extends MalformedPayloadException {

    private final String value;
    private final String reason;

    public InvalidProductSkuException(String value, String reason) {
        super("Invalid product sku '" + value + "': " + reason);
        this.value = value;
        this.reason = reason;
    }

    public String value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}
