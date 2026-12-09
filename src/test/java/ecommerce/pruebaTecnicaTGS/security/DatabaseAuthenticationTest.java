package ecommerce.pruebaTecnicaTGS.security;

import ecommerce.pruebaTecnicaTGS.model.User;
import ecommerce.pruebaTecnicaTGS.model.UserRole;
import ecommerce.pruebaTecnicaTGS.model.UserStatus;
import ecommerce.pruebaTecnicaTGS.repository.UserRepository;
import ecommerce.pruebaTecnicaTGS.service.PasswordHashService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DatabaseAuthenticationTest {

    private static final String RAW_PASSWORD = "clave-segura-123";

    @Mock
    private UserRepository userRepository;

    private AuthenticationManager authenticationManager;

    @BeforeEach
    void setUp() {
        DatabaseUserDetailsService userDetailsService = new DatabaseUserDetailsService(userRepository);
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(new BCryptPasswordEncoder());
        authenticationManager = new ProviderManager(provider);
    }

    @Test
    void authenticatesActiveUserByEmailAndMapsRole() {
        User user = user(UserStatus.ACTIVE);
        when(userRepository.findByEmailIgnoreCase("ANA@EXAMPLE.COM")).thenReturn(Optional.of(user));

        Authentication result = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(" ANA@EXAMPLE.COM ", RAW_PASSWORD)
        );

        assertTrue(result.isAuthenticated());
        assertTrue(result.getPrincipal() instanceof AuthenticatedUserDetails);
        AuthenticatedUserDetails principal = (AuthenticatedUserDetails) result.getPrincipal();
        assertEquals(7L, principal.getUserId());
        assertEquals("ana@example.com", principal.getUsername());
        assertTrue(principal.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_CUSTOMER")));
        verify(userRepository).findByEmailIgnoreCase("ANA@EXAMPLE.COM");
    }

    @Test
    void authenticatesUserByIdentificationWhenEmailDoesNotMatch() {
        User user = user(UserStatus.ACTIVE);
        when(userRepository.findByEmailIgnoreCase("10203040")).thenReturn(Optional.empty());
        when(userRepository.findByNumberIdentification("10203040")).thenReturn(Optional.of(user));

        Authentication result = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("10203040", RAW_PASSWORD)
        );

        assertTrue(result.isAuthenticated());
        assertEquals("ana@example.com", result.getName());
        verify(userRepository).findByNumberIdentification("10203040");
    }

    @Test
    void authenticatesEmployeeAndMapsEmployeeRole() {
        User user = user(UserRole.EMPLOYEE, UserStatus.ACTIVE);
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));

        Authentication result = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("ana@example.com", RAW_PASSWORD)
        );

        assertTrue(result.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));
    }

    @Test
    void rejectsWrongPassword() {
        when(userRepository.findByEmailIgnoreCase("ana@example.com"))
                .thenReturn(Optional.of(user(UserStatus.ACTIVE)));

        assertThrows(org.springframework.security.authentication.BadCredentialsException.class,
                () -> authenticationManager.authenticate(
                        UsernamePasswordAuthenticationToken.unauthenticated("ana@example.com", "incorrecta")
                ));
    }

    @Test
    void rejectsInactiveUser() {
        when(userRepository.findByEmailIgnoreCase("ana@example.com"))
                .thenReturn(Optional.of(user(UserStatus.INACTIVE)));

        assertThrows(DisabledException.class,
                () -> authenticationManager.authenticate(
                        UsernamePasswordAuthenticationToken.unauthenticated("ana@example.com", RAW_PASSWORD)
                ));
    }

    @Test
    void rejectsUnknownUser() {
        when(userRepository.findByEmailIgnoreCase("nadie@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByNumberIdentification("nadie@example.com")).thenReturn(Optional.empty());

        assertThrows(org.springframework.security.authentication.BadCredentialsException.class,
                () -> authenticationManager.authenticate(
                        UsernamePasswordAuthenticationToken.unauthenticated("nadie@example.com", RAW_PASSWORD)
                ));
    }

    private User user(UserStatus status) {
        return user(UserRole.CUSTOMER, status);
    }

    private User user(UserRole role, UserStatus status) {
        User user = new User(
                "10203040", "Ana", "Pérez", new PasswordHashService().hash(RAW_PASSWORD),
                "3001234567", "ana@example.com", role
        );
        ReflectionTestUtils.setField(user, "id", 7L);
        user.update("Ana", "Pérez", null, "3001234567", "ana@example.com", status);
        return user;
    }
}
