package com.digalco.erp.shared.infrastructure.external.projection;

public record PaymentMethodProjection(
        String forpag,
        String des,
        boolean recimp) {
}