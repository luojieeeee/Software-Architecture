package com.jianai.app.auth;

import com.jianai.app.auth.dto.RegisterRequest;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegisterRequestTest {
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();

    @AfterAll
    static void closeFactory() {
        FACTORY.close();
    }

    @Test
    void normalizesUsernameAndPhoneAndPreservesPassword() {
        RegisterRequest request = new RegisterRequest(" customer_1 ", " 13912345678 ", "Secret123!", "Secret123!");
        assertEquals("customer_1", request.username());
        assertEquals("13912345678", request.phone());
        assertTrue(FACTORY.getValidator().validate(request).isEmpty());
    }

    @Test
    void rejectsMismatchedPasswords() {
        assertFalse(FACTORY.getValidator().validate(
                new RegisterRequest("customer1", "13912345678", "Secret123!", "Other123!")).isEmpty());
    }

    @Test
    void rejectsInvalidNamesPhonesAndPasswords() {
        for (RegisterRequest request : new RegisterRequest[]{
                new RegisterRequest("abc", "13912345678", "Secret123!", "Secret123!"),
                new RegisterRequest("customer1", "12345678901", "Secret123!", "Secret123!"),
                new RegisterRequest("customer1", "13912345678", "short", "short"),
                new RegisterRequest("customer1", "13912345678", "中文密码12345678", "中文密码12345678"),
                new RegisterRequest(null, null, null, null)}) {
            assertFalse(FACTORY.getValidator().validate(request).isEmpty());
        }
    }
}
