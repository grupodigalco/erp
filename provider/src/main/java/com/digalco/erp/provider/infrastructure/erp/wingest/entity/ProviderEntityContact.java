package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import jakarta.persistence.Embeddable;

@Embeddable
public class ProviderEntityContact {

    public ProviderEntityContact() {
        this.tel1 = "";
        this.tel2 = "";
        this.email = "";
        this.percon = "";
    }

    private String tel1;
    private String tel2;
    private String email;
    private String percon;

    public String getTel1() { return tel1; }
    public void setTel1(String tel1) { this.tel1 = tel1; }

    public String getTel2() { return tel2; }
    public void setTel2(String tel2) { this.tel2 = tel2; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPercon() { return percon; }
    public void setPercon(String percon) { this.percon = percon; }
}
