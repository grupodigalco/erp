package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import com.digalco.erp.provider.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

@Embeddable
public class ProviderEntityAddress {

    public ProviderEntityAddress() {
        this.call1 = "";
        this.call2 = "";
        this.codpos = "";
        this.usuprop = "";
    }

    @Column(name = "CALL1", nullable = false, length = 100)
    private String call1;

    @Column(name = "CALL2", nullable = false, length = 100)
    private String call2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODPOS", nullable = false, length = 10)
    private String codpos;

    @Column(name = "USUPROP", nullable = false, length = 1048576)
    private String usuprop;

    public String getCall1() { return call1; }
    public void setCall1(String call1) { this.call1 = call1; }

    public String getCall2() { return call2; }
    public void setCall2(String call2) { this.call2 = call2; }

    public String getCodpos() { return codpos; }
    public void setCodpos(String codpos) { this.codpos = codpos; }

    public String getUsuprop() { return usuprop; }
    public void setUsuprop(String usuprop) { this.usuprop = usuprop; }
}
