package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "clientes")
public class CustomerEntity {

    public CustomerEntity() {
    }

    @Id
    @Column(name = "CODCLI", nullable = false, precision = 7, scale = 0)
    private Integer codcli;

    @Embedded
    private CustomerEntityIdentification identification = new CustomerEntityIdentification();

    @Embedded
    private CustomerEntityCommercial commercial = new CustomerEntityCommercial();

    @Embedded
    private CustomerEntityPaymentMethod paymentMethod = new CustomerEntityPaymentMethod();

    @Embedded
    private CustomerEntityContact contact = new CustomerEntityContact();

    @Embedded
    private CustomerEntityAddress address = new CustomerEntityAddress();

    @Embedded
    private CustomerEntityOthersFields othersFields = new CustomerEntityOthersFields();

    public Integer getCodcli() { return codcli; }
    public void setCodcli(Integer codcli) { this.codcli = codcli; }

    public CustomerEntityIdentification getIdentification() { return identification; }
    public void setIdentification(CustomerEntityIdentification identification) { this.identification = identification; }

    public CustomerEntityCommercial getCommercial() { return commercial; }
    public void setCommercial(CustomerEntityCommercial commercial) { this.commercial = commercial; }

    public CustomerEntityPaymentMethod getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(CustomerEntityPaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; }

    public CustomerEntityContact getContact() { return contact; }
    public void setContact(CustomerEntityContact contact) { this.contact = contact; }

    public CustomerEntityAddress getAddress() { return address; }
    public void setAddress(CustomerEntityAddress address) { this.address = address; }

    public CustomerEntityOthersFields getOthersFields() { return othersFields; }
    public void setOthersFields(CustomerEntityOthersFields othersFields) { this.othersFields = othersFields; }
}