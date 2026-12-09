package ecommerce.pruebaTecnicaTGS.service;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHashServiceTest {

    private final PasswordHashService passwordHashService = new PasswordHashService();

    @Test
    void hashEncodesPasswordWithBcrypt() {
        String rawPassword = "clave-de-prueba-123";

        String hash = passwordHashService.hash(rawPassword);

        assertNotEquals(rawPassword, hash);
        assertTrue(new BCryptPasswordEncoder().matches(rawPassword, hash));
    }
}
