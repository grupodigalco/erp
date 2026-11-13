package com.digalco.erp.testsupport.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The guard of the deliberate duplication of the line reconciliation block between the sales note
 * gateway and the purchase note gateway (ADR-029).
 * <p>
 * The two blocks are a 1:1 copy offset by a few lines. The duplication is deliberate: the line
 * entities live in different modules and in different tables ({@code albfacli} and
 * {@code albfaclp}) and share no supertype, so a shared engine would need a fictitious generic
 * SPI that re-encodes the {@code IDRECNO} / {@code IDLINEA} knowledge and would break the
 * per-method transactional demarcation of ADR-057 §2.2. What protects the duplication is this
 * scanner: it fails when the two sides stop agreeing.
 * <p>
 * The scanner is static and side-effect free: it reads the two gateway sources and returns the
 * list of violations, empty when the two gateways are symmetric. It never throws on unexpected
 * input: a missing file, a missing method or a missing signal is a violation, not an exception.
 */
public final class LineReconciliationSymmetryScanner {

    // The private helpers that make up the reconciliation block. Both gateways must declare them.
    public static final List<String> RECONCILIATION_METHODS = List.of(
            "reconcileLines",
            "indexByLineNumber",
            "removedLines",
            "addedLines",
            "reconciledLines",
            "reserveLineIds",
            "lineEntities",
            "lineNumber",
            "verifyReconciledLines");

    // The anchor of the block: the first helper of the reconciliation, in both gateways.
    private static final String BLOCK_ANCHOR = "reconcileLines";

    // The canonical counter of the block of line identifiers (ADR-026). Both gateways must
    // reserve the IDLINEA block through the very same key.
    private static final String LINE_ID_COUNTER_KEY = "TechnicalSequenceKey.forLineId()";

    // The declaration of a private method: the modifier, the return type and the name.
    private static final Pattern METHOD_DECLARATION = Pattern.compile(
            "(?m)^\\s*private\\s+(?:static\\s+)?(?:final\\s+)?[\\w<>,\\[\\]. ?]+?\\s+(\\w+)\\s*\\(");

    // The dropped lines are deleted with the entity manager, one row at a time.
    private static final Pattern DELETE_REMOVED_LINES = Pattern.compile("deleteAll\\s*\\(\\s*removed\\s*\\)");

    // A bulk delete would bypass the entity lifecycle of every dropped line.
    private static final Pattern BULK_DELETE = Pattern.compile("delete(?:All)?InBatch");

    // The pairing of the lines by their line number, the key the mapper writes into NUMLIN.
    private static final Pattern PAIR_BY_LINE_NUMBER = Pattern.compile(
            "getIdentification\\s*\\(\\s*\\)\\s*\\.\\s*getNumlin\\s*\\(\\s*\\)");

    private LineReconciliationSymmetryScanner() {
    }

    /**
     * The violations of the symmetry between the two gateways. The list is empty when the two
     * reconciliation blocks agree.
     *
     * @param salesGateway    the source of the sales note gateway
     * @param purchaseGateway the source of the purchase note gateway
     * @return the violations, never null and never throwing
     */
    public static List<String> violations(Path salesGateway, Path purchaseGateway) {
        List<String> violations = new ArrayList<>();
        try {
            Side sales = read(salesGateway, "sales", violations);
            Side purchase = read(purchaseGateway, "purchase", violations);
            if (sales == null || purchase == null) {
                return List.copyOf(violations);
            }
            compareMethodSets(sales, purchase, violations);
            compareSignals(sales, purchase, violations);
        } catch (RuntimeException e) {
            violations.add("the scan of the line reconciliation failed: " + e);
        }
        return List.copyOf(violations);
    }

    private static void compareMethodSets(Side sales, Side purchase, List<String> violations) {
        for (Side side : List.of(sales, purchase)) {
            if (side.block == null) {
                violations.add(side.label + ": the reconciliation block anchored on '" + BLOCK_ANCHOR + "' is missing");
            }
        }
        if (sales.block == null || purchase.block == null) {
            return;
        }
        Set<String> salesMethods = declaredMethods(sales.block);
        Set<String> purchaseMethods = declaredMethods(purchase.block);
        for (String method : RECONCILIATION_METHODS) {
            if (!salesMethods.contains(method)) {
                violations.add(sales.label + ": the reconciliation block does not declare '" + method + "'");
            }
            if (!purchaseMethods.contains(method)) {
                violations.add(purchase.label + ": the reconciliation block does not declare '" + method + "'");
            }
        }
        for (String method : onlyIn(salesMethods, purchaseMethods)) {
            violations.add(sales.label + ": the reconciliation block declares '" + method + "' and "
                    + purchase.label + " does not");
        }
        for (String method : onlyIn(purchaseMethods, salesMethods)) {
            violations.add(purchase.label + ": the reconciliation block declares '" + method + "' and "
                    + sales.label + " does not");
        }
    }

    private static void compareSignals(Side sales, Side purchase, List<String> violations) {
        for (Side side : List.of(sales, purchase)) {
            if (side.block == null) {
                continue;
            }
            if (!side.content.contains(LINE_ID_COUNTER_KEY)) {
                violations.add(side.label + ": the IDLINEA block is not reserved through " + LINE_ID_COUNTER_KEY);
            }
            if (!DELETE_REMOVED_LINES.matcher(side.block).find()) {
                violations.add(side.label + ": the dropped lines are not deleted one by one "
                        + "(the delete of the removed lines is missing)");
            }
            if (BULK_DELETE.matcher(side.content).find()) {
                violations.add(side.label + ": the dropped lines are deleted in bulk");
            }
            if (!PAIR_BY_LINE_NUMBER.matcher(side.block).find()) {
                violations.add(side.label + ": the lines are not paired by NUMLIN");
            }
        }
    }

    private static Set<String> onlyIn(Set<String> left, Set<String> right) {
        Set<String> result = new TreeSet<>(left);
        result.removeAll(right);
        return result;
    }

    private static Set<String> declaredMethods(String block) {
        Set<String> names = new TreeSet<>();
        Matcher matcher = METHOD_DECLARATION.matcher(block);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    private static Side read(Path gateway, String label, List<String> violations) {
        if (gateway == null) {
            violations.add(label + ": the source of the gateway is not defined");
            return null;
        }
        String content;
        try {
            content = Files.readString(gateway, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            violations.add(label + ": the source of the gateway cannot be read: " + gateway);
            return null;
        }
        return new Side(label, content, blockOf(content));
    }

    // The reconciliation block runs from the declaration of its first helper to the end of the
    // file, where the two gateways are a 1:1 copy of each other.
    private static String blockOf(String content) {
        Matcher matcher = METHOD_DECLARATION.matcher(content);
        while (matcher.find()) {
            if (BLOCK_ANCHOR.equals(matcher.group(1))) {
                return content.substring(matcher.start());
            }
        }
        return null;
    }

    private static final class Side {

        private final String label;

        private final String content;

        private final String block;

        private Side(String label, String content, String block) {
            this.label = label;
            this.content = content;
            this.block = block;
        }
    }
}
