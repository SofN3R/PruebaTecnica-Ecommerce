package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.user.CreateUserRequest;
import ecommerce.pruebaTecnicaTGS.dto.user.CustomerProfileRequest;
import ecommerce.pruebaTecnicaTGS.dto.user.EmployeeProfileRequest;
import ecommerce.pruebaTecnicaTGS.dto.user.UpdateUserRequest;
import ecommerce.pruebaTecnicaTGS.dto.user.UserResponse;
import ecommerce.pruebaTecnicaTGS.model.Customer;
import ecommerce.pruebaTecnicaTGS.model.Employee;
import ecommerce.pruebaTecnicaTGS.model.User;
import ecommerce.pruebaTecnicaTGS.model.UserRole;
import ecommerce.pruebaTecnicaTGS.model.UserStatus;
import ecommerce.pruebaTecnicaTGS.repository.CustomerOrderRepository;
import ecommerce.pruebaTecnicaTGS.repository.CustomerRepository;
import ecommerce.pruebaTecnicaTGS.repository.EmployeeRepository;
import ecommerce.pruebaTecnicaTGS.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private CustomerOrderRepository orderRepository;
    @Mock
    private PasswordHashService passwordHashService;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(
                userRepository, customerRepository, employeeRepository, orderRepository, passwordHashService
        );
    }

    @Test
    void createCustomerHashesPasswordAndCreatesDefaultCustomerProfile() {
        when(passwordHashService.hash("clave-segura-123")).thenReturn("bcrypt-hash");
        doAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 12L);
            return user;
        }).when(userRepository).saveAndFlush(any(User.class));
        when(customerRepository.saveAndFlush(any(Customer.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse result = userService.create(customerRequest());

        assertEquals(12L, result.id());
        assertEquals(UserRole.CUSTOMER, result.role());
        assertEquals("ana@example.com", result.email());
        assertEquals("Bogotá", result.customerProfile().city());
        assertFalse(result.customerProfile().frequentCustomer());
        assertNull(result.employeeProfile());
        verify(passwordHashService).hash("clave-segura-123");
        verify(customerRepository).saveAndFlush(any(Customer.class));
    }

    @Test
    void createEmployeeCreatesEmployeeProfile() {
        CreateUserRequest request = new CreateUserRequest(
                "10203041", "Luis", "Gómez", "clave-segura-123", "3000000000",
                "luis@example.com", UserRole.EMPLOYEE, null,
                new EmployeeProfileRequest("Administrador", "PRODUCTS,ORDERS")
        );
        doAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 13L);
            return user;
        }).when(userRepository).saveAndFlush(any(User.class));
        when(employeeRepository.saveAndFlush(any(Employee.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse result = userService.create(request);

        assertEquals(UserRole.EMPLOYEE, result.role());
        assertEquals("Administrador", result.employeeProfile().position());
        assertNull(result.customerProfile());
        verify(employeeRepository).saveAndFlush(any(Employee.class));
    }

    @Test
    void createRejectsDuplicateIdentification() {
        when(userRepository.existsByNumberIdentification("10203040")).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> userService.create(customerRequest())
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void createRejectsDuplicateEmailIgnoringCase() {
        when(userRepository.existsByNumberIdentification("10203040")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("ana@example.com")).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> userService.create(customerRequest())
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void createRejectsProfileThatDoesNotMatchRole() {
        CreateUserRequest request = new CreateUserRequest(
                "10203040", "Ana", "Pérez", "clave-segura-123", null,
                "ana@example.com", UserRole.CUSTOMER, null,
                new EmployeeProfileRequest("Asesora", null)
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> userService.create(request)
        );

        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
        verify(userRepository, never()).existsByNumberIdentification(any());
    }

    @Test
    void updateCustomerPreservesPasswordWhenNoneIsProvidedAndUpdatesProfile() {
        User user = user(12L, UserRole.CUSTOMER);
        Customer customer = new Customer(user, "Bogotá", "Calle 1");
        customer.refreshFrequentCustomer(true);
        user.setCustomer(customer);
        when(userRepository.findDetailedById(12L)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("ana.nueva@example.com", 12L)).thenReturn(false);
        when(customerRepository.findByUser_Id(12L)).thenReturn(Optional.of(customer));
        when(userRepository.saveAndFlush(user)).thenReturn(user);

        UpdateUserRequest request = new UpdateUserRequest(
                "Ana María", "Pérez", null, "3001234567", "ana.nueva@example.com", UserStatus.ACTIVE,
                new CustomerProfileRequest("Medellín", "Carrera 2"), null
        );
        UserResponse result = userService.update(12L, request);

        assertEquals("Ana María", result.firstName());
        assertEquals("ana.nueva@example.com", result.email());
        assertEquals("Medellín", result.customerProfile().city());
        assertTrue(result.customerProfile().frequentCustomer());
        assertEquals("original-hash", user.getPasswordHash());
        verify(passwordHashService, never()).hash(any());
    }

    @Test
    void updateChangesPasswordOnlyAfterHashingIt() {
        User user = user(12L, UserRole.CUSTOMER);
        Customer customer = new Customer(user, "Bogotá", "Calle 1");
        user.setCustomer(customer);
        when(userRepository.findDetailedById(12L)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("ana@example.com", 12L)).thenReturn(false);
        when(customerRepository.findByUser_Id(12L)).thenReturn(Optional.of(customer));
        when(passwordHashService.hash("nueva-clave-123")).thenReturn("new-bcrypt-hash");
        when(userRepository.saveAndFlush(user)).thenReturn(user);

        userService.update(12L, new UpdateUserRequest(
                "Ana", "Pérez", "nueva-clave-123", null, "ana@example.com", UserStatus.ACTIVE,
                new CustomerProfileRequest(null, null), null
        ));

        assertEquals("new-bcrypt-hash", user.getPasswordHash());
        verify(passwordHashService).hash("nueva-clave-123");
    }

    @Test
    void updateRejectsEmailUsedByAnotherUser() {
        User user = user(12L, UserRole.CUSTOMER);
        user.setCustomer(new Customer(user, null, null));
        when(userRepository.findDetailedById(12L)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("taken@example.com", 12L)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> userService.update(12L, new UpdateUserRequest(
                        "Ana", "Pérez", null, null, "taken@example.com", UserStatus.ACTIVE,
                        new CustomerProfileRequest(null, null), null
                ))
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void deleteRejectsUserWithOrders() {
        User user = user(12L, UserRole.CUSTOMER);
        when(userRepository.findDetailedById(12L)).thenReturn(Optional.of(user));
        when(orderRepository.existsByUser_Id(12L)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> userService.delete(12L)
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(customerRepository, never()).deleteByUser_Id(12L);
        verify(userRepository, never()).delete(user);
    }

    @Test
    void deleteRemovesUnusedCustomerProfileAndUser() {
        User user = user(12L, UserRole.CUSTOMER);
        Customer customer = new Customer(user, null, null);
        user.setCustomer(customer);
        when(userRepository.findDetailedById(12L)).thenReturn(Optional.of(user));
        when(orderRepository.existsByUser_Id(12L)).thenReturn(false);

        userService.delete(12L);

        assertNull(user.getCustomer());
        verify(customerRepository).deleteByUser_Id(12L);
        verify(userRepository).delete(user);
        verify(userRepository).flush();
    }

    @Test
    void findByIdReturnsNotFoundForMissingUser() {
        when(userRepository.findDetailedById(999L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> userService.findById(999L)
        );

        assertEquals(HttpStatus.NOT_FOUND.value(), exception.getStatusCode().value());
    }

    private CreateUserRequest customerRequest() {
        return new CreateUserRequest(
                " 10203040 ", " Ana ", " Pérez ", "clave-segura-123", " 3001234567 ",
                " ANA@EXAMPLE.COM ", UserRole.CUSTOMER,
                new CustomerProfileRequest(" Bogotá ", " Calle 1 "), null
        );
    }

    private User user(Long id, UserRole role) {
        User user = new User("10203040", "Ana", "Pérez", "original-hash", "3001234567",
                "ana@example.com", role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
