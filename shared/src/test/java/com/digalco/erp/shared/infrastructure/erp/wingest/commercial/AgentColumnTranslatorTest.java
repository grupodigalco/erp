package com.digalco.erp.shared.infrastructure.erp.wingest.commercial;

import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AgentColumnTranslator (agent ↔ codrep)")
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
    @DisplayName("Every known agent is case-insensitive (toLowerCase(ROOT) before the switch)")
    void agent_known_case_insensitive_projects_to_expected_codrep(String agentName, int expectedCodrep) {
        assertThat(AgentColumnTranslator.toColumn(AgentName.create(agentName)))
                .as("AgentName '%s' must map to codrep %d regardless of case", agentName, expectedCodrep)
                .isEqualTo(expectedCodrep);
    }

    @Test
    @DisplayName("Unknown agent ('acme') → codrep 4 (DEFAULT_CODREP fallback)")
    void agent_unknown_name_falls_back_to_codrep_4() {
        assertThat(AgentColumnTranslator.toColumn(AgentName.create("acme")))
                .as("Any name not in {digalco, zoca, digamac, prost} must collapse to the default codrep 4")
                .isEqualTo(DEFAULT_CODREP);
    }

    @Test
    @DisplayName("Null agent → codrep 4 (DEFAULT_CODREP fallback, defensive without NPE)")
    void agent_null_falls_back_to_codrep_4() {
        assertThat(AgentColumnTranslator.toColumn(null))
                .as("A null agent must collapse to the default codrep 4 — no NPE, no special branch")
                .isEqualTo(DEFAULT_CODREP);
    }

    @Test
    @DisplayName("toDomain(known code) → the canonical agent name")
    void to_domain_of_a_known_code_returns_the_agent_name() {
        assertThat(AgentColumnTranslator.toDomain(102))
                .contains(AgentName.create("DIGALCO"));
        assertThat(AgentColumnTranslator.toDomain(111))
                .contains(AgentName.create("ZOCA"));
        assertThat(AgentColumnTranslator.toDomain(107))
                .contains(AgentName.create("DIGAMAC"));
        assertThat(AgentColumnTranslator.toDomain(103))
                .contains(AgentName.create("PROST"));
    }

    @Test
    @DisplayName("toDomain(NONE code 4) → empty — NONE means 'no agent'")
    void to_domain_of_the_none_code_returns_empty() {
        assertThat(AgentColumnTranslator.toDomain(4))
                .as("the NONE code carries no agent, so the read path returns absence")
                .isEmpty();
    }

    @Test
    @DisplayName("toDomain(unknown code) → empty — the catalogue never invents an agent")
    void to_domain_of_an_unknown_code_returns_empty() {
        assertThat(AgentColumnTranslator.toDomain(9999)).isEmpty();
    }

    @Test
    @DisplayName("toDomain(null) → empty (agent absence, no NPE)")
    void to_domain_of_null_returns_empty() {
        assertThat(AgentColumnTranslator.toDomain(null)).isEmpty();
    }

    @ParameterizedTest(name = "codrep {0} → {1} → codrep {0}")
    @CsvSource({
            "102, DIGALCO",
            "111, ZOCA",
            "107, DIGAMAC",
            "103, PROST"
    })
    @DisplayName("toColumn(toDomain(code)) → the very same code")
    void to_column_of_to_domain_returns_the_same_code(int code, String agentName) {
        assertThat(AgentColumnTranslator.toDomain(code))
                .contains(AgentName.create(agentName));
        assertThat(AgentColumnTranslator.toColumn(AgentName.create(agentName)))
                .isEqualTo(code);
    }
}
