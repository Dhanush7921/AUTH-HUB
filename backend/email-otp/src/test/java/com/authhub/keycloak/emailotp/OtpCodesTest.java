package com.authhub.keycloak.emailotp;

import org.junit.jupiter.api.Test;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class OtpCodesTest {
    @Test void generatesNumericCodesOfRequestedLength() {
        for (int i = 0; i < 1000; i++) assertTrue(OtpCodes.generate(6).matches("\\d{6}"));
        assertThrows(IllegalArgumentException.class, () -> OtpCodes.generate(4));
    }
    @Test void codesAreNotRepeatedTrivially() {
        var s = new HashSet<String>();
        for (int i = 0; i < 200; i++) s.add(OtpCodes.generate(6));
        assertTrue(s.size() > 190);
    }
    @Test void verifiesOnlyTheRightCode() {
        String salt = OtpCodes.newSalt();
        String h = OtpCodes.hash(salt, "123456");
        assertTrue(OtpCodes.matches(salt, h, "123456"));
        assertTrue(OtpCodes.matches(salt, h, " 123456 "));
        assertFalse(OtpCodes.matches(salt, h, "123457"));
        assertFalse(OtpCodes.matches(salt, h, "12345a"));
        assertFalse(OtpCodes.matches(salt, h, null));
        assertFalse(OtpCodes.matches(OtpCodes.newSalt(), h, "123456"));
    }
}
