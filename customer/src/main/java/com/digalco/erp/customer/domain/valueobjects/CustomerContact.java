package com.digalco.erp.customer.domain.valueobjects;

/**
 * Composite value object grouping the contact-related attributes of a
 * customer: phone, email and contact-person name. Every field is
 * <strong>optional</strong> — the HTTP DTO carries no {@code @NotNull}
 * constraints, and the domain performs no validation here. Format
 * constraints (e.g. {@code @Email}, {@code @Pattern}) are applied at the
 * controller boundary via {@code @Valid} and are not duplicated inside
 * this VO.
 *
 * @param phone                  customer phone (free-form, format checked at @Valid)
 * @param email                  customer email (format checked at @Valid)
 * @param contactPersonFirstName contact-person first name (free-form)
 * @param contactPersonLastName  contact-person last name (free-form)
 */
public record CustomerContact(
        String phone,
        String email,
        String contactPersonFirstName,
        String contactPersonLastName) {

    /**
     * Factory mirroring the canonical record constructor. Reserved as a seam
     * to add normalization or validation logic later without breaking
     * existing call sites.
     *
     * @param phone                  customer phone (nullable, free-form)
     * @param email                  customer email (nullable, format checked at @Valid)
     * @param contactPersonFirstName contact-person first name (nullable)
     * @param contactPersonLastName  contact-person last name (nullable)
     * @return a new {@code CustomerContact}
     */
    public static CustomerContact create(
            String phone,
            String email,
            String contactPersonFirstName,
            String contactPersonLastName) {
        return new CustomerContact(phone, email, contactPersonFirstName, contactPersonLastName);
    }
}
