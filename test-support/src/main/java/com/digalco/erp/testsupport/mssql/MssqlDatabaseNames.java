package com.digalco.erp.testsupport.mssql;

public final class MssqlDatabaseNames {

    public static final String DATABASE_PROPERTY = "erp.test.mssql.database";
    public static final String DEFAULT_DATABASE = "erp_bridge_it";
    public static final String MODULE_PREFIX = "erp_bridge_it_";

    private MssqlDatabaseNames() {
    }

    public static String resolve(String explicitName, String workingDirectory) {
        if (explicitName != null && !explicitName.isBlank()) {
            String sanitized = sanitize(explicitName);
            if (!sanitized.isBlank()) {
                return sanitized;
            }
        }

        String moduleToken = moduleToken(workingDirectory);
        if (!moduleToken.isBlank()) {
            return MODULE_PREFIX + moduleToken;
        }

        return DEFAULT_DATABASE;
    }

    private static String moduleToken(String workingDirectory) {
        if (workingDirectory == null || workingDirectory.isBlank()) {
            return "";
        }
        String normalized = workingDirectory.replace('\\', '/');
        int lastSeparator = normalized.lastIndexOf('/');
        String lastSegment = lastSeparator < 0 ? normalized : normalized.substring(lastSeparator + 1);
        return sanitize(lastSegment);
    }

    private static String sanitize(String raw) {
        String lowered = raw.toLowerCase();
        StringBuilder builder = new StringBuilder(lowered.length());
        boolean lastWasUnderscore = false;
        for (int index = 0; index < lowered.length(); index++) {
            char character = lowered.charAt(index);
            boolean allowed = (character >= 'a' && character <= 'z')
                    || (character >= '0' && character <= '9')
                    || character == '_';
            char replacement = allowed ? character : '_';
            if (replacement == '_' && lastWasUnderscore) {
                continue;
            }
            builder.append(replacement);
            lastWasUnderscore = replacement == '_';
        }
        return trimUnderscores(builder.toString());
    }

    private static String trimUnderscores(String value) {
        int start = 0;
        int end = value.length();
        while (start < end && value.charAt(start) == '_') {
            start++;
        }
        while (end > start && value.charAt(end - 1) == '_') {
            end--;
        }
        return value.substring(start, end);
    }
}
