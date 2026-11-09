package com.digalco.erp.purchase.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

@Embeddable
public class PurchaseNoteEntityCommercialConditions {

    public PurchaseNoteEntityCommercialConditions() {
        this.forpag = "";
    }

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "FORPAG", nullable = false, length = 2)
    private String forpag;

    public String getForpag() { return forpag; }
    public void setForpag(String forpag) { this.forpag = forpag; }
}
