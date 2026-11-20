package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshotComparator;
import com.digalco.erp.shared.application.audit.http.AuditResultDto;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import java.util.List;
import java.util.Optional;

public final class SalesNoteAuditor {

    private final ErpSalesNoteAuditGateway gateway;

    private final SalesNotePaymentMethodResolver paymentMethodResolver;

    private final SalesNotePostalCodeResolver postalCodeResolver;

    public SalesNoteAuditor(ErpSalesNoteAuditGateway gateway,
                            SalesNotePaymentMethodResolver paymentMethodResolver,
                            SalesNotePostalCodeResolver postalCodeResolver) {
        this.gateway = gateway;
        this.paymentMethodResolver = paymentMethodResolver;
        this.postalCodeResolver = postalCodeResolver;
    }

    // The delivery address is optional in the contract: a note without one has nothing to
    // resolve, so the catalogue of postal codes is not consulted.
    private static Address deliveryAddress(SalesNote note) {
        ShippingDetails shippingDetails = note.shippingDetails();
        return shippingDetails == null ? null : shippingDetails.deliveryAddress();
    }

    // The expected snapshot is built first, because the document key lives in it: the key is
    // built by the external ERP adapter, so both sides of a comparison always agree on it.
    public AuditResultDto audit(SalesNote note) {
        PaymentMethodProjection paymentMethod = paymentMethodResolver.resolve(note.paymentMethod());
        // The expected side is the state the external ERP would hold after the write, so the
        // delivery postal code is the canonical one of the catalogue and never the value that
        // arrived in the payload.
        PostalCodeProjection postalCode = postalCodeResolver.resolve(deliveryAddress(note));
        AuditSnapshot expected = gateway.expectedSnapshot(note, paymentMethod, postalCode);
        Optional<AuditSnapshot> actual = gateway.findSnapshot(note.id());
        if (actual.isEmpty()) {
            return AuditResultDto.missingInErp(expected.documentKey());
        }
        List<AuditDiscrepancy> discrepancies = AuditSnapshotComparator.compare(expected, actual.get());
        return AuditResultDto.from(expected.documentKey(), discrepancies);
    }
}
