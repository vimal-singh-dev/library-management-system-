package com.libraryos.iam.security;

import com.libraryos.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class PasswordPolicyValidator {

    public void validate(String password) {
        if (password == null || password.length() < 10 || password.length() > 128) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD",
                    "Password must be between 10 and 128 characters.");
        }
        boolean hasUpper = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = password.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        boolean hasSpecial = password.chars().anyMatch(ch -> !Character.isLetterOrDigit(ch));

        if (!hasUpper || !hasLower || !hasDigit || !hasSpecial) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD",
                    "Password must include uppercase, lowercase, numeric digit, and special character.");
        }
    }
}
