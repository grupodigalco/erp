package com.digalco.erp.customer.infrastructure.external.wingest.mapper.commercial;

import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityCommercial;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.domain.valueobjects.AgentName;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.TransportType;

import java.util.Locale;

public final class CommercialMapper {

    private static final int DEFAULT_CODREP = 4;

    private static final String TIPPOR_RECOGERAN = "Recogerán";
    private static final String TIPPOR_RECOGEN_AGENCIA = "Recogen en Agencia";
    private static final String TIPPOR_PORTES_DEBIDOS = "Portes Debidos";
    private static final String TIPPOR_PORTES_PAGADOS = "Portes Pagados";

    private CommercialMapper() {
    }

    public static void apply(CustomerEntity entity,
                             CustomerCommercial commercial,
                             CustomerIdentification identification) {
        CustomerEntityCommercial w = entity.getCommercial();
        w.setTipfac(mapBillingType(commercial.billingType()));
        w.setRiecon(commercial.creditRisk().amount());
        w.setConrie(commercial.creditRisk().amount().signum() > 0);
        w.setTippor(resolveTippor(commercial.transportType(), commercial.shippingService()));
        w.setCodrep(mapAgent(commercial.agent()));
        w.setTipcli(resolveTipcli(commercial.customerType(), identification));
    }

    public static CustomerCommercial toDomain(CustomerEntityCommercial commercial) {
        return new CustomerCommercial(
                BillingType.MONTHLY,
                commercial.getRiecon() != null ? new CreditRisk(commercial.getRiecon()) : null,
                new CustomerTypeName(""),
                new AgentName(""),
                TransportType.PAID,
                new ShippingServiceName(MappingUtils.nz(commercial.getTippor())),
                null);
    }

    public static String resolveTipcli(CustomerTypeName customerType, CustomerIdentification id) {
        String typeValue = customerType != null ? customerType.value() : null;
        String regime = id.vatRegime() != null ? id.vatRegime().code() : null;

        if ("Distribución".equalsIgnoreCase(typeValue)) {
            boolean hasInvestmentRegime = "R1".equals(regime) || "R2".equals(regime);
            if (hasInvestmentRegime && id.taxInvestment()) {
                return "DIS2";
            }
            return "DIS";
        }

        if ("R2".equals(regime)) {
            return "EMPP";
        }

        Activity activity = id.activity();
        if (activity.hasActivity("COL"))         return "COL";
        if (activity.hasActivity("ORG"))         return "ORG";
        if (activity.hasActivity("EMPP"))        return "EMPP";
        if (activity.hasActivity("Particulares")) return "PAR";
        return "PAR";
    }

    private static String mapBillingType(BillingType billingType) {
        return switch (billingType) {
            case DAILY     -> "DI";
            case WEEKLY    -> "SE";
            case MONTHLY   -> "ME";
            case DEPOSIT30 -> "D3";
        };
    }

    private static int mapAgent(AgentName agent) {
        if (agent == null) {
            return DEFAULT_CODREP;
        }
        String normalized = agent.value().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "digalco" -> 102;
            case "zoca"    -> 111;
            case "digamac" -> 107;
            case "prost"   -> 103;
            default        -> DEFAULT_CODREP;
        };
    }

    private static String resolveTippor(TransportType transportType, ShippingServiceName shippingService) {
        String s = shippingService != null ? shippingService.value() : null;
        if (TIPPOR_RECOGERAN.equals(s)) {
            return TIPPOR_RECOGERAN;
        }
        if (TIPPOR_RECOGEN_AGENCIA.equals(s)) {
            return TIPPOR_RECOGEN_AGENCIA;
        }
        return transportType == TransportType.DUE ? TIPPOR_PORTES_DEBIDOS : TIPPOR_PORTES_PAGADOS;
    }
}