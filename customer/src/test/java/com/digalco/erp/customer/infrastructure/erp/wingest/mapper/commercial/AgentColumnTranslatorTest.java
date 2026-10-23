package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AgentColumnTranslator (agent → codrep)")
class AgentColumnTranslatorTest {

    private static final int DEFAULT_CODREP = WingestAgentCode.NONE.code();

    @Test
    @DisplayName("digalco → codrep 102")
    void agent_digalco_projects_to_codrep_102() {
        assertThat(AgentColumnTranslator.toColumn(AgentName.create("digalco")))
                .isEqualTo(102);
    }

    @Test
    @DisplayName("zoca → codrep 111")
    void agent_zoca_projects_to_codrep_111() {
        assertThat(AgentColumnTranslator.toColumn(AgentName.create("zoca")))
                .isEqualTo(111);
    }

    @Test
    @DisplayName("digamac → codrep 107")
    void agent_digamac_projects_to_codrep_107() {
        assertThat(AgentColumnTranslator.toColumn(AgentName.create("digamac")))
                .isEqualTo(107);
    }

    @Test
    @DisplayName("prost → codrep 103")
    void agent_prost_projects_to_codrep_103() {
        assertThat(AgentColumnTranslator.toColumn(AgentName.create("prost")))
                .isEqualTo(103);
    }

    @ParameterizedTest(name = "agent \"{0}\" → codrep {1} (case-insensitive)")
    @CsvSource({
            "DIGALCO, 102",
            "Zoca,    111",
            "DigAlCo, 102"
    })
    @DisplayName("Cada agente conocido es case-insensitive (toLowerCase(ROOT) antes del switch)")
    void agent_known_case_insensitive_projects_to_expected_codrep(String agentName, int expectedCodrep) {
        assertThat(AgentColumnTranslator.toColumn(AgentName.create(agentName)))
                .as("AgentName '%s' must map to codrep %d regardless of case", agentName, expectedCodrep)
                .isEqualTo(expectedCodrep);
    }

    @Test
    @DisplayName("Agente desconocido ('acme') → codrep 4 (DEFAULT_CODREP fallback)")
    void agent_unknown_name_falls_back_to_codrep_4() {
        assertThat(AgentColumnTranslator.toColumn(AgentName.create("acme")))
                .as("Any name not in {digalco, zoca, digamac, prost} must collapse to the default codrep 4")
                .isEqualTo(DEFAULT_CODREP);
    }

    @Test
    @DisplayName("Agente null → codrep 4 (DEFAULT_CODREP fallback, defensivo sin NPE)")
    void agent_null_falls_back_to_codrep_4() {
        assertThat(AgentColumnTranslator.toColumn(null))
                .as("A null agent must collapse to the default codrep 4 — no NPE, no special branch")
                .isEqualTo(DEFAULT_CODREP);
    }
}
