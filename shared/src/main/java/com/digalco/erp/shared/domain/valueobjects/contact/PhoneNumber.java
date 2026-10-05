package com.digalco.erp.shared.domain.valueobjects.contact;


public record PhoneNumber(PhonePrefix prefix, String subscriberNumber) {

    public static final int MAX_SUBSCRIBER_LENGTH = 15;

    public PhoneNumber {
    }

    public static PhoneNumber create(String prefixString, String subscriberNumberString) {
        PhonePrefix resolved = null;
        if (prefixString != null && !prefixString.isBlank()) {
            resolved = PhonePrefix.create(prefixString);
        }
        return create(resolved, subscriberNumberString);
    }

    public static PhoneNumber create(PhonePrefix prefix, String subscriberNumberString) {
        if (subscriberNumberString == null || subscriberNumberString.isBlank()) {
            throw new InvalidPhoneNumberException("subscriberNumber", subscriberNumberString,
                    "must not be blank");
        }
        if (subscriberNumberString.length() > MAX_SUBSCRIBER_LENGTH) {
            throw new InvalidPhoneNumberException("subscriberNumber", subscriberNumberString,
                    "exceeds maximum length of " + MAX_SUBSCRIBER_LENGTH);
        }
        return new PhoneNumber(prefix, subscriberNumberString);
    }

    public String value() {
        if (subscriberNumber == null) {
            return "";
        }
        if (prefix == null) {
            return subscriberNumber;
        }
        return prefix.value() + subscriberNumber;
    }

    public String localNumber() {
        return subscriberNumber;
    }
}