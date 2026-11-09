package com.digalco.erp.shared.infrastructure.erp.wingest.counter.key;

import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;

import java.util.Objects;
import java.util.Set;

// A Wingest-internal technical sequence: nobody sends the number, so the bridge allocates it
// with an atomic increment of the stored value (ADR-026).
public record TechnicalSequenceKey(NewContadorEntityId id) implements WingestCounterKey {

    private static final String SALES_ID_ELEMENT = "IDVENTA";
    private static final String PURCHASE_ID_ELEMENT = "IDCOMPRA";
    private static final String SHIPPING_LINE_ID_ELEMENT = "IDENVLIN";
    private static final String RELATED_ACCOUNT_ELEMENT = "ACUENREL";
    private static final String LINE_ID_ELEMENT = "IDLINEA";

    private static final Set<String> TECHNICAL_ELEMENTS = Set.of(
            SALES_ID_ELEMENT, PURCHASE_ID_ELEMENT, SHIPPING_LINE_ID_ELEMENT,
            RELATED_ACCOUNT_ELEMENT, LINE_ID_ELEMENT);

    private static final String UNIVERSAL_CHANNEL = "ZZ";
    private static final int UNIVERSAL_EXERCISE = 99;

    public TechnicalSequenceKey {
        Objects.requireNonNull(id, "id");
        if (!TECHNICAL_ELEMENTS.contains(id.getElemento())) {
            throw new IllegalArgumentException(
                    "Counter element '" + id.getElemento() + "' does not belong to the technical sequence family");
        }
    }

    public static TechnicalSequenceKey forSalesId() {
        return new TechnicalSequenceKey(new NewContadorEntityId(UNIVERSAL_CHANNEL, UNIVERSAL_EXERCISE, SALES_ID_ELEMENT));
    }

    public static TechnicalSequenceKey forPurchaseId() {
        return new TechnicalSequenceKey(new NewContadorEntityId(UNIVERSAL_CHANNEL, UNIVERSAL_EXERCISE, PURCHASE_ID_ELEMENT));
    }

    public static TechnicalSequenceKey forShippingLineId() {
        return new TechnicalSequenceKey(new NewContadorEntityId(UNIVERSAL_CHANNEL, UNIVERSAL_EXERCISE, SHIPPING_LINE_ID_ELEMENT));
    }

    public static TechnicalSequenceKey forRelatedAccount() {
        return new TechnicalSequenceKey(new NewContadorEntityId(UNIVERSAL_CHANNEL, UNIVERSAL_EXERCISE, RELATED_ACCOUNT_ELEMENT));
    }

    public static TechnicalSequenceKey forLineId() {
        return new TechnicalSequenceKey(new NewContadorEntityId(UNIVERSAL_CHANNEL, UNIVERSAL_EXERCISE, LINE_ID_ELEMENT));
    }
}
