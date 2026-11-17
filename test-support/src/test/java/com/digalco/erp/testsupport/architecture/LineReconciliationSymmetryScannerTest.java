package com.digalco.erp.testsupport.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The guard of the deliberate duplication of the line reconciliation block (ADR-029). The two
 * gateways are a 1:1 copy of each other and the duplication is deliberate, so what is protected
 * here is the symmetry, not the absence of the duplication.
 */
@DisplayName("Line reconciliation symmetry guard")
class LineReconciliationSymmetryScannerTest {

    private static final String SALES_GATEWAY =
            "sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java";

    private static final String PURCHASE_GATEWAY =
            "purchase/src/main/java/com/digalco/erp/purchase/note/infrastructure/erp/wingest/gateway/WingestPurchaseNoteGateway.java";

    @TempDir
    Path workspace;

    @Test
    @DisplayName("the sales and the purchase gateways reconcile their lines in the same way")
    void the_sales_and_the_purchase_gateways_reconcile_their_lines_in_the_same_way() {
        Path reactorRoot = reactorRoot();

        List<String> violations = LineReconciliationSymmetryScanner.violations(
                reactorRoot.resolve(SALES_GATEWAY),
                reactorRoot.resolve(PURCHASE_GATEWAY));

        assertThat(violations)
                .as("the reconciliation block of %s and the one of %s must stay symmetric",
                        SALES_GATEWAY, PURCHASE_GATEWAY)
                .isEmpty();
    }

    @Test
    @DisplayName("a gateway that reserves the block of line identifiers through another key is reported")
    void a_gateway_that_reserves_the_block_through_another_key_is_reported() throws IOException {
        write("SalesGateway.java", gateway("TechnicalSequenceKey.forSalesId()"));
        write("PurchaseGateway.java", gateway("TechnicalSequenceKey.forLineId()"));

        List<String> violations = scan();

        assertThat(violations).anyMatch(violation -> violation.contains("sales")
                && violation.contains("TechnicalSequenceKey.forLineId()"));
    }

    @Test
    @DisplayName("a gateway that deletes the dropped lines in bulk is reported")
    void a_gateway_that_deletes_the_dropped_lines_in_bulk_is_reported() throws IOException {
        write("SalesGateway.java", gateway("TechnicalSequenceKey.forLineId()").replace(
                "lineRepository.deleteAll(removed);", "lineRepository.deleteAllInBatch(removed);"));
        write("PurchaseGateway.java", gateway("TechnicalSequenceKey.forLineId()"));

        List<String> violations = scan();

        assertThat(violations).anyMatch(violation -> violation.contains("bulk"));
    }

    @Test
    @DisplayName("a gateway that does not pair the lines by NUMLIN is reported")
    void a_gateway_that_does_not_pair_the_lines_by_numlin_is_reported() throws IOException {
        write("SalesGateway.java", gateway("TechnicalSequenceKey.forLineId()").replace(
                "line.getIdentification().getNumlin()", "line.getIdentification().getIdlinea()"));
        write("PurchaseGateway.java", gateway("TechnicalSequenceKey.forLineId()"));

        List<String> violations = scan();

        assertThat(violations).anyMatch(violation -> violation.contains("NUMLIN"));
    }

    @Test
    @DisplayName("a gateway that misses a reconciliation helper is reported")
    void a_gateway_that_misses_a_reconciliation_helper_is_reported() throws IOException {
        write("SalesGateway.java", gateway("TechnicalSequenceKey.forLineId()")
                .replace("private void verifyReconciledLines(", "private void verifyLines("));
        write("PurchaseGateway.java", gateway("TechnicalSequenceKey.forLineId()"));

        List<String> violations = scan();

        assertThat(violations).anyMatch(violation -> violation.contains("verifyReconciledLines"));
    }

    @Test
    @DisplayName("a missing gateway source is a violation and not an exception")
    void a_missing_gateway_source_is_a_violation_and_not_an_exception() throws IOException {
        write("PurchaseGateway.java", gateway("TechnicalSequenceKey.forLineId()"));

        List<String> violations = LineReconciliationSymmetryScanner.violations(
                workspace.resolve("SalesGateway.java"),
                workspace.resolve("AbsentGateway.java"));

        assertThat(violations).anyMatch(violation -> violation.contains("cannot be read"));
    }

    private List<String> scan() {
        return LineReconciliationSymmetryScanner.violations(
                workspace.resolve("SalesGateway.java"),
                workspace.resolve("PurchaseGateway.java"));
    }

    private void write(String fileName, String content) throws IOException {
        Files.writeString(workspace.resolve(fileName), content, StandardCharsets.UTF_8);
    }

    // A synthetic gateway that declares the whole reconciliation block, so the scanner can be
    // exercised without touching the real ones.
    private static String gateway(String counterKey) {
        return """
                package com.digalco.erp.gateway;

                public class Gateway {

                    private void reconcileLines(Object note, Integer exercise, Integer number) {
                        lineRepository.deleteAll(removed);
                        lineRepository.saveAll(reconciledLines(note, incoming, storedByLineNumber, reservedIds));
                    }

                    private Map<Integer, Object> indexByLineNumber(List<Object> stored) {
                        return Map.of();
                    }

                    private List<Object> removedLines(List<Object> stored, List<Object> incoming) {
                        return stored.stream()
                                .filter(line -> !incomingLineNumbers.contains(line.getIdentification().getNumlin()))
                                .toList();
                    }

                    private List<Object> addedLines(List<Object> incoming, Map<Integer, Object> storedByLineNumber) {
                        return List.of();
                    }

                    private List<Object> reconciledLines(Object note, List<Object> incoming,
                                                       Map<Integer, Object> storedByLineNumber, List<Integer> reservedIds) {
                        return List.of();
                    }

                    private List<Integer> reserveLineIds(int count) {
                        return counterService.nextLineIds(%s, count, "TML").stream()
                                .map(Math::toIntExact)
                                .toList();
                    }

                    private List<Object> lineEntities(Object note, List<Integer> lineIds) {
                        return List.of();
                    }

                    private Integer lineNumber(Object line) {
                        return 1;
                    }

                    private void verifyReconciledLines(Object note, Integer exercise, Integer number) {
                    }
                }
                """.formatted(counterKey);
    }

    // The reactor root is the ancestor directory that holds every module of the build.
    private static Path reactorRoot() {
        Path candidate = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (candidate != null) {
            if (Files.isDirectory(candidate.resolve("sales")) && Files.isDirectory(candidate.resolve("purchase"))) {
                return candidate;
            }
            candidate = candidate.getParent();
        }
        throw new IllegalStateException("Reactor root not found from " + System.getProperty("user.dir"));
    }
}
