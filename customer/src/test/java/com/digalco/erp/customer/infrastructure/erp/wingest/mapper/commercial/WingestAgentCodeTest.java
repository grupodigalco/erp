package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WingestAgentCode (catálogo de agentes + default del CODREP)")
class WingestAgentCodeTest {

    @Test
    @DisplayName("NONE es el código por defecto (4)")
    void none_is_the_default_code() {
        assertThat(WingestAgentCode.NONE.code()).isEqualTo(4);
    }

    @Test
    @DisplayName("Cada agente conocido mapea a su código de columna")
    void known_agents_map_to_their_code() {
        assertThat(WingestAgentCode.DIGALCO.code()).isEqualTo(102);
        assertThat(WingestAgentCode.ZOCA.code()).isEqualTo(111);
        assertThat(WingestAgentCode.DIGAMAC.code()).isEqualTo(107);
        assertThat(WingestAgentCode.PROST.code()).isEqualTo(103);
    }

    @Test
    @DisplayName("of(null) → NONE (ausencia de agente, sin NPE)")
    void of_null_agent_returns_none() {
        assertThat(WingestAgentCode.of(null))
                .as("a null agent must collapse to NONE — no NPE, no special branch")
                .isEqualTo(WingestAgentCode.NONE);
    }

    @Test
    @DisplayName("of(agente conocido) → su código, sin importar mayúsculas/minúsculas")
    void of_known_agent_returns_its_code_case_insensitively() {
        assertThat(WingestAgentCode.of(AgentName.create("digalco"))).isEqualTo(WingestAgentCode.DIGALCO);
        assertThat(WingestAgentCode.of(AgentName.create("DIGALCO"))).isEqualTo(WingestAgentCode.DIGALCO);
        assertThat(WingestAgentCode.of(AgentName.create("Zoca"))).isEqualTo(WingestAgentCode.ZOCA);
        assertThat(WingestAgentCode.of(AgentName.create("digamac"))).isEqualTo(WingestAgentCode.DIGAMAC);
        assertThat(WingestAgentCode.of(AgentName.create("prost"))).isEqualTo(WingestAgentCode.PROST);
    }

    @Test
    @DisplayName("of(agente desconocido) → NONE")
    void of_unknown_agent_returns_none() {
        assertThat(WingestAgentCode.of(AgentName.create("acme")))
                .as("any name outside the catalogue must collapse to NONE")
                .isEqualTo(WingestAgentCode.NONE);
    }

    @Test
    @DisplayName("of(agente con valor null) → NONE (sin NPE al buscar en el catálogo)")
    void of_agent_with_null_value_returns_none() {
        assertThat(WingestAgentCode.of(new AgentName(null)))
                .as("a null agent value must NOT reach the catalogue lookup — it would throw NPE")
                .isEqualTo(WingestAgentCode.NONE);
    }
}
