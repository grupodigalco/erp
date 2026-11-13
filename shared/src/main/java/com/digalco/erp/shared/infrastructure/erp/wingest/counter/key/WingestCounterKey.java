package com.digalco.erp.shared.infrastructure.erp.wingest.counter.key;

import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;

// A counter key of the Wingest 'newcontador' table. The two counter families of ADR-026 have
// opposite rules — a Datom-owned counter is only advanced, a technical sequence is allocated —
// so they are two separate types and never one shared parameter type.
public sealed interface WingestCounterKey permits DomainCounterKey, TechnicalSequenceKey {

    NewContadorEntityId id();
}
