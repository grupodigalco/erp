package com.digalco.erp.shared.infrastructure.erp.wingest.commercial;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TipporColumnLabels (textos literales de la columna TIPPOR de Wingest)")
class TipporColumnLabelsTest {

    @Test
    @DisplayName("Los cuatro textos son los literales exactos que Wingest almacena en TIPPOR")
    void labels_are_the_exact_wingest_literals() {
        assertThat(TipporColumnLabels.RECOGERAN).isEqualTo("Recogerán");
        assertThat(TipporColumnLabels.RECOGEN_AGENCIA).isEqualTo("Recogen en Agencia");
        assertThat(TipporColumnLabels.PORTES_DEBIDOS).isEqualTo("Portes Debidos");
        assertThat(TipporColumnLabels.PORTES_PAGADOS).isEqualTo("Portes Pagados");
    }
}
