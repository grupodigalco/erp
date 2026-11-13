package com.digalco.erp.shared.infrastructure.erp.wingest.counter.key;

import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;

import java.util.Objects;
import java.util.Set;

// A Datom-owned counter: Datom owns the number, so the bridge never generates it and only
// advances the stored value when the incoming number is strictly greater (ADR-026).
public record DomainCounterKey(NewContadorEntityId id) implements WingestCounterKey {

    private static final String SALES_NOTE_ELEMENT = "NUMALBCLI";
    private static final String PURCHASE_NOTE_ELEMENT = "NUMALBPRO";
    private static final String CUSTOMER_ELEMENT = "CODCLI";
    private static final String PROVIDER_ELEMENT = "CODPRO";

    private static final Set<String> DOMAIN_ELEMENTS = Set.of(
            SALES_NOTE_ELEMENT, PURCHASE_NOTE_ELEMENT, CUSTOMER_ELEMENT, PROVIDER_ELEMENT);

    private static final String NOTE_CHANNEL = "B";
    private static final String UNIVERSAL_CHANNEL = "ZZ";
    private static final int UNIVERSAL_EXERCISE = 99;

    public DomainCounterKey {
        Objects.requireNonNull(id, "id");
        if (!DOMAIN_ELEMENTS.contains(id.getElemento())) {
            throw new IllegalArgumentException(
                    "Counter element '" + id.getElemento() + "' does not belong to the Datom-owned counter family");
        }
    }

    public static DomainCounterKey forSalesNote(int eje) {
        return new DomainCounterKey(new NewContadorEntityId(NOTE_CHANNEL, storedExercise(eje), SALES_NOTE_ELEMENT));
    }

    public static DomainCounterKey forPurchaseNote(int eje) {
        return new DomainCounterKey(new NewContadorEntityId(NOTE_CHANNEL, storedExercise(eje), PURCHASE_NOTE_ELEMENT));
    }

    public static DomainCounterKey forCustomer() {
        return new DomainCounterKey(new NewContadorEntityId(UNIVERSAL_CHANNEL, UNIVERSAL_EXERCISE, CUSTOMER_ELEMENT));
    }

    public static DomainCounterKey forProvider() {
        return new DomainCounterKey(new NewContadorEntityId(UNIVERSAL_CHANNEL, UNIVERSAL_EXERCISE, PROVIDER_ELEMENT));
    }

    // The fiscal exercise of a note counter is keyed the way Wingest stores it: the EJE column
    // is a two digit column, so the key carries the two digit form of the exercise and the note
    // and its counter always share the same exercise (ADR-037).
    private static int storedExercise(int eje) {
        return eje % 100;
    }
}
