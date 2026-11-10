package com.digalco.erp.purchase.application.error;

import com.digalco.erp.shared.domain.exception.MalformedPayloadException;

// The window of the batch audit is part of the request, so an absent or inverted range is a
// malformed payload and not a business rule.
public final class InvalidAuditBatchRangeException extends MalformedPayloadException {

    public InvalidAuditBatchRangeException(String message) {
        super(message);
    }
}
