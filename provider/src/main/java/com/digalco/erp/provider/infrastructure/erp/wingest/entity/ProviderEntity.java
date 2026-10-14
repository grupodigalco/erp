package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "proveedo")
public class ProviderEntity {

    public ProviderEntity() {
    }

    @Id
    @Column(name = "CODPRO", nullable = false, precision = 7, scale = 0)
    private Integer codpro;

    @Embedded
    private ProviderEntityIdentification identification = new ProviderEntityIdentification();

    @Embedded
    private ProviderEntityCommercial commercial = new ProviderEntityCommercial();

    @Embedded
    private ProviderEntityPaymentMethod paymentMethod = new ProviderEntityPaymentMethod();

    @Embedded
    private ProviderEntityContact contact = new ProviderEntityContact();

    @Embedded
    private ProviderEntityAddress address = new ProviderEntityAddress();

    @Embedded
    private ProviderEntityOthersFields othersFields = new ProviderEntityOthersFields();

    public Integer getCodpro() { return codpro; }
    public void setCodpro(Integer codpro) { this.codpro = codpro; }

    public ProviderEntityIdentification getIdentification() { return identification; }
    public void setIdentification(ProviderEntityIdentification identification) { this.identification = identification; }

    public ProviderEntityCommercial getCommercial() { return commercial; }
    public void setCommercial(ProviderEntityCommercial commercial) { this.commercial = commercial; }

    public ProviderEntityPaymentMethod getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(ProviderEntityPaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; }

    public ProviderEntityContact getContact() { return contact; }
    public void setContact(ProviderEntityContact contact) { this.contact = contact; }

    public ProviderEntityAddress getAddress() { return address; }
    public void setAddress(ProviderEntityAddress address) { this.address = address; }

    public ProviderEntityOthersFields getOthersFields() { return othersFields; }
    public void setOthersFields(ProviderEntityOthersFields othersFields) { this.othersFields = othersFields; }
}
