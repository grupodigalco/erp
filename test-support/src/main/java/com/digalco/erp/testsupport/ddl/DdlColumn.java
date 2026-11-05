package com.digalco.erp.testsupport.ddl;

public record DdlColumn(String name, String type, int length, int precision, int scale,
                         boolean max, boolean nullable, boolean identity) {
}
