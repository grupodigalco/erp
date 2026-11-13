package com.digalco.erp.shared.application.audit.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyScope;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The shared HTTP contract of the audit")
class AuditHttpContractTest {

    private static final String DOCUMENT_KEY = "26/000042";

    @Test
    @DisplayName("The absence of the document in the ERP is built with the canonical vocabulary")
    void missingInErp_builds_the_canonical_vocabulary() {
        AuditResultDto result = AuditResultDto.missingInErp(DOCUMENT_KEY);

        assertThat(result.documentKey()).isEqualTo(DOCUMENT_KEY);
        assertThat(result.discrepancies())
                .extracting(
                        AuditDiscrepancyDto::documentKey,
                        AuditDiscrepancyDto::scope,
                        AuditDiscrepancyDto::lineNumber,
                        AuditDiscrepancyDto::code,
                        AuditDiscrepancyDto::field,
                        AuditDiscrepancyDto::expectedValue,
                        AuditDiscrepancyDto::actualValue,
                        AuditDiscrepancyDto::severity)
                .containsExactly(tuple(
                        DOCUMENT_KEY,
                        AuditDiscrepancyScope.HEADER,
                        null,
                        AuditDiscrepancyCode.NOTE_MISSING_IN_ERP,
                        null,
                        null,
                        null,
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("The field of a discrepancy travels as the semantic label of the column")
    void from_renders_the_field_as_the_semantic_label_of_the_column() {
        AuditDiscrepancy header = new AuditDiscrepancy(DOCUMENT_KEY, AuditDiscrepancyScope.HEADER, null,
                AuditDiscrepancyCode.HEADER_FIELD_MISMATCH, AuditColumnKey.CUSTOMER_CODE, "00001", "00002",
                AuditDiscrepancySeverity.ERROR);
        AuditDiscrepancy line = new AuditDiscrepancy(DOCUMENT_KEY, AuditDiscrepancyScope.LINE, 3,
                AuditDiscrepancyCode.LINE_FIELD_MISMATCH, AuditColumnKey.UNIT_PRICE, "10", "11",
                AuditDiscrepancySeverity.ERROR);

        AuditResultDto result = AuditResultDto.from(DOCUMENT_KEY, List.of(header, line));

        assertThat(result.discrepancies())
                .extracting(AuditDiscrepancyDto::field)
                .containsExactly("CUSTOMER_CODE", "lines[3].UNIT_PRICE");
    }

    @Test
    @DisplayName("A note the ERP holds and Datom did not send is a warning finding with the key of the note")
    void unexpectedInErp_builds_a_warning_finding_with_the_key_of_the_note() {
        AuditUnexpectedNoteDto unexpected = AuditUnexpectedNoteDto.unexpectedInErp(DOCUMENT_KEY);

        assertThat(unexpected.type()).isEqualTo(AuditDiscrepancyCode.NOTE_UNEXPECTED_IN_ERP);
        assertThat(unexpected.documentKey()).isEqualTo(DOCUMENT_KEY);
        assertThat(unexpected.severity()).isEqualTo(AuditDiscrepancySeverity.WARNING);
    }
}
