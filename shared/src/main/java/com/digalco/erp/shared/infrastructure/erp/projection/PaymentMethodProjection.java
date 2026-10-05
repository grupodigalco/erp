package com.digalco.erp.shared.infrastructure.erp.projection;

public record PaymentMethodProjection(
        String forpag,
        String des,
        boolean recimp) {
}