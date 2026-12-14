package com.libraryos.iam.security;

import com.libraryos.shared.config.LibraryOsProperties;
import com.libraryos.shared.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class AuthSecurityUnitTest {

    @Test
    void passwordPolicyRejectsWeakPasswordsAndAcceptsStrongOnes() {
        PasswordPolicyValidator validator = new PasswordPolicyValidator();

        assertThatThrownBy(() -> validator.validate("short"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> validator.validate("alllowercase123!"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> validator.validate("NoSpecialChar123"))
                .isInstanceOf(BusinessException.class);
        assertThatCode(() -> validator.validate("LibraryOS@2026!"))
                .doesNotThrowAnyException();
    }

    @Test
    void mfaServiceEncryptsAndDecryptsTotpSecretSafely() {
        LibraryOsProperties props = new LibraryOsProperties(
                new LibraryOsProperties.Security("secret-key-min-32-chars-1234567890", 15, 7, false, "Lax", 5, 15,
                        List.of("http://localhost:3000"), "libraryos-mfa-32byte-aes-key-2026!", "webhook-secret"),
                null, null, null, null
        );
        MfaService mfa = new MfaService(props);
        String raw = mfa.generateSecret();
        String encrypted = mfa.encrypt(raw);

        assertThat(encrypted).isNotEqualTo(raw);
        assertThat(mfa.decrypt(encrypted)).isEqualTo(raw);
        assertThat(mfa.buildOtpAuthUri("user@libraryos.local", raw)).contains("otpauth://totp/LibraryOS:user@libraryos.local");
    }
}
