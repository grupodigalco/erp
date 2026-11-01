package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.WingestAgentCode;
import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

@Embeddable
public class SalesNoteLineEntityHeaderData {

    public SalesNoteLineEntityHeaderData() {
        this.codcli = 0;
        // Fixed operator fallback for lines written without a real user code.
        this.codusu = "TML";
        this.numpedcli = "";
        // The agent catalogue owns the fallback code of the column.
        this.codrep = WingestAgentCode.NONE.code();
    }

    @Column(name = "CODCLI", nullable = false, precision = 7, scale = 0)
    private Integer codcli;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODUSU", nullable = false, length = 4)
    private String codusu;

    @Column(name = "NUMPEDCLI", nullable = false, length = 30)
    private String numpedcli;

    @Column(name = "CODREP", nullable = false, precision = 7, scale = 0)
    private Integer codrep;

    public Integer getCodcli() { return codcli; }
    public void setCodcli(Integer codcli) { this.codcli = codcli; }

    public String getCodusu() { return codusu; }
    public void setCodusu(String codusu) { this.codusu = codusu; }

    public String getNumpedcli() { return numpedcli; }
    public void setNumpedcli(String numpedcli) { this.numpedcli = numpedcli; }

    public Integer getCodrep() { return codrep; }
    public void setCodrep(Integer codrep) { this.codrep = codrep; }
}
