package com.digalco.erp.shared.application.projection;

public record PaymentMethodProjection(
        String forpag,
        String des,
        boolean recimp) {
}