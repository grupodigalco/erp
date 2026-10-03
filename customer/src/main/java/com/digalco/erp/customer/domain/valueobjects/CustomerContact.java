package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.Email;
import com.digalco.erp.shared.domain.valueobjects.PhoneNumber;

/**
 * Composite value object grouping the contact-related attributes of a
 * customer: phone (a {@code PhonePrefix + subscriberNumber} pair), email
 * and contact-person name.
 * <p>
 * The contact itself is <strong>optional</strong>: a {@link Customer} may
 * carry a {@code null} contact. When the contact is present, every
 * sub-VO is mandatory (each carries its own invariant):
 * <ul>
 *   <li>{@link PhoneNumber} &mdash; nullable international dial prefix
 *       ({@code +<1-4 digits>}) + non-blank local number. The country of
 *       the phone is implicit in the E.164 prefix; the bridge does NOT
 *       maintain a country-prefix mapping. See ADR-011.</li>
 *   <li>{@link Email} &mdash; structurally valid {@code local@domain.tld}
 *       address.</li>
 *   <li>{@link ContactPersonFirstName} &mdash; non-null and non-blank.</li>
 *   <li>{@link ContactPersonLastName} &mdash; non-null (blank allowed by
 *       design, since some contacts have no last name).</li>
 * </ul>
 * Each sub-VO enforces its own invariant from its factory. No
 * cross-VO validation lives here.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(PhoneNumber, Email, ContactPersonFirstName,
 *       ContactPersonLastName)} — passes through to the canonical
 *       constructor. Sub-VOs are expected to be already validated.</li>
 *   <li>{@code new CustomerContact(...)} — unvalidated, for Entity →
 *       Domain. The canonical constructor accepts any combination
 *       including {@code null} on every field. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param phone                  phone pair (prefix + subscriberNumber)
 * @param email                  email address (structurally valid)
 * @param contactPersonFirstName contact-person first name (non-blank)
 * @param contactPersonLastName  contact-person last name (non-null, blank allowed)
 */
public record CustomerContact(
        PhoneNumber phone,
        Email email,
        ContactPersonFirstName contactPersonFirstName,
        ContactPersonLastName contactPersonLastName) {

    /**
     * Pass-through factory for DTO → Domain. Sub-VOs are expected to
     * be already validated by their own factories.
     *
     * @return a new {@code CustomerContact}
     */
    public static CustomerContact create(
            PhoneNumber phone,
            Email email,
            ContactPersonFirstName contactPersonFirstName,
            ContactPersonLastName contactPersonLastName) {
        return new CustomerContact(phone, email, contactPersonFirstName, contactPersonLastName);
    }
}