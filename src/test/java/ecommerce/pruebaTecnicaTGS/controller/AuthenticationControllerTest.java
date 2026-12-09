package ecommerce.pruebaTecnicaTGS.controller;

import ecommerce.pruebaTecnicaTGS.dto.auth.LoginRequest;
import ecommerce.pruebaTecnicaTGS.dto.auth.LoginResponse;
import ecommerce.pruebaTecnicaTGS.model.User;
import ecommerce.pruebaTecnicaTGS.model.UserRole;
import ecommerce.pruebaTecnicaTGS.security.AuthenticatedUserDetails;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationControllerTest {

    @Mock
    private AuthenticationManager authenticationManager;

    private HttpSessionSecurityContextRepository securityContextRepository;
    private AuthenticationController controller;

    @BeforeEach
    void setUp() {
        securityContextRepository = new HttpSessionSecurityContextRepository();
        controller = new AuthenticationController(
                authenticationManager,
                new ChangeSessionIdAuthenticationStrategy(),
                securityContextRepository
        );
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void loginReturnsSafeUserDataAndPersistsSessionContext() {
        AuthenticatedUserDetails principal = new AuthenticatedUserDetails(user());
        Authentication authenticated = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities()
        );
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authenticated);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        LoginResponse result = controller.login(new LoginRequest("ana@example.com", "clave"), request, response);

        assertEquals(7L, result.userId());
        assertEquals("ana@example.com", result.email());
        assertEquals(UserRole.CUSTOMER, result.role());
        HttpSession session = request.getSession(false);
        assertNotNull(session);
        assertNotNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    }

    @Test
    void loginReturnsUnauthorizedForInvalidCredentials() {
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("invalid"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.login(new LoginRequest("ana@example.com", "incorrecta"), request, response));

        assertEquals(401, exception.getStatusCode().value());
        assertNull(request.getSession(false));
        verify(authenticationManager).authenticate(any(Authentication.class));
    }

    @Test
    void currentUserReturnsSafeUserData() {
        LoginResponse result = controller.currentUser(new AuthenticatedUserDetails(user()));

        assertEquals(7L, result.userId());
        assertEquals("Ana", result.firstName());
        assertEquals("Pérez", result.lastName());
        assertEquals("ana@example.com", result.email());
        verify(authenticationManager, never()).authenticate(any(Authentication.class));
    }

    private User user() {
        User user = new User(
                "10203040", "Ana", "Pérez", "bcrypt-hash", "3001234567",
                "ana@example.com", UserRole.CUSTOMER
        );
        org.springframework.test.util.ReflectionTestUtils.setField(user, "id", 7L);
        return user;
    }
}
