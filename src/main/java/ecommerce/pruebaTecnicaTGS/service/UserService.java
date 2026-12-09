package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.user.CreateUserRequest;
import ecommerce.pruebaTecnicaTGS.dto.user.CustomerProfileRequest;
import ecommerce.pruebaTecnicaTGS.dto.user.CustomerProfileResponse;
import ecommerce.pruebaTecnicaTGS.dto.user.EmployeeProfileRequest;
import ecommerce.pruebaTecnicaTGS.dto.user.EmployeeProfileResponse;
import ecommerce.pruebaTecnicaTGS.dto.user.UpdateUserRequest;
import ecommerce.pruebaTecnicaTGS.dto.user.UserResponse;
import ecommerce.pruebaTecnicaTGS.model.Customer;
import ecommerce.pruebaTecnicaTGS.model.Employee;
import ecommerce.pruebaTecnicaTGS.model.User;
import ecommerce.pruebaTecnicaTGS.model.UserRole;
import ecommerce.pruebaTecnicaTGS.repository.CustomerOrderRepository;
import ecommerce.pruebaTecnicaTGS.repository.CustomerRepository;
import ecommerce.pruebaTecnicaTGS.repository.EmployeeRepository;
import ecommerce.pruebaTecnicaTGS.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final EmployeeRepository employeeRepository;
    private final CustomerOrderRepository orderRepository;
    private final PasswordHashService passwordHashService;

    public UserService(
            UserRepository userRepository,
            CustomerRepository customerRepository,
            EmployeeRepository employeeRepository,
            CustomerOrderRepository orderRepository,
            PasswordHashService passwordHashService
    ) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.employeeRepository = employeeRepository;
        this.orderRepository = orderRepository;
        this.passwordHashService = passwordHashService;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return userRepository.findAllByOrderByIdAsc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return toResponse(getUser(id));
    }

    public UserResponse create(CreateUserRequest request) {
        validateProfile(request.role(), request.customerProfile(), request.employeeProfile());
        String identification = request.numberIdentification().trim();
        String email = normalizeEmail(request.email());
        if (userRepository.existsByNumberIdentification(identification)) {
            throw duplicate("identificación", identification);
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw duplicate("correo", email);
        }

        User user = new User(
                identification,
                request.firstName().trim(),
                request.lastName().trim(),
                passwordHashService.hash(request.password()),
                normalize(request.phoneNumber()),
                email,
                request.role()
        );
        userRepository.saveAndFlush(user);
        saveProfile(user, request.customerProfile(), request.employeeProfile());
        return toResponse(user);
    }

    public UserResponse update(Long id, UpdateUserRequest request) {
        User user = getUser(id);
        validateProfile(user.getRole(), request.customerProfile(), request.employeeProfile());
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw duplicate("correo", email);
        }

        String passwordHash = request.password() == null || request.password().isBlank()
                ? null : passwordHashService.hash(request.password());
        user.update(
                request.firstName().trim(),
                request.lastName().trim(),
                passwordHash,
                normalize(request.phoneNumber()),
                email,
                request.status()
        );
        saveProfile(user, request.customerProfile(), request.employeeProfile());
        return toResponse(userRepository.saveAndFlush(user));
    }

    public void delete(Long id) {
        User user = getUser(id);
        if (orderRepository.existsByUser_Id(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No se puede eliminar el usuario porque tiene órdenes asociadas."
            );
        }

        if (user.getRole() == UserRole.CUSTOMER) {
            user.setCustomer(null);
            customerRepository.deleteByUser_Id(id);
        } else {
            user.setEmployee(null);
            employeeRepository.deleteByUser_Id(id);
        }
        userRepository.delete(user);
        userRepository.flush();
    }

    private void saveProfile(User user, CustomerProfileRequest customerProfile,
                             EmployeeProfileRequest employeeProfile) {
        if (user.getRole() == UserRole.CUSTOMER) {
            String city = normalize(customerProfile.city());
            String address = normalize(customerProfile.address());
            Customer customer = customerRepository.findByUser_Id(user.getId()).orElse(null);
            if (customer == null) {
                customer = customerRepository.saveAndFlush(new Customer(user, city, address));
            } else {
                customer.update(city, address);
            }
            user.setCustomer(customer);
        } else {
            String position = employeeProfile.position().trim();
            String permissions = normalize(employeeProfile.permissions());
            Employee employee = employeeRepository.findByUser_Id(user.getId()).orElse(null);
            if (employee == null) {
                employee = employeeRepository.saveAndFlush(new Employee(user, position, permissions));
            } else {
                employee.update(position, permissions);
            }
            user.setEmployee(employee);
        }
    }

    private void validateProfile(UserRole role, CustomerProfileRequest customerProfile,
                                 EmployeeProfileRequest employeeProfile) {
        boolean valid = role == UserRole.CUSTOMER
                ? customerProfile != null && employeeProfile == null
                : employeeProfile != null && customerProfile == null;
        if (!valid) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Se debe enviar únicamente el perfil correspondiente al rol del usuario."
            );
        }
    }

    private User getUser(Long id) {
        return userRepository.findDetailedById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró el usuario con id " + id
                ));
    }

    private UserResponse toResponse(User user) {
        CustomerProfileResponse customer = user.getCustomer() == null ? null
                : new CustomerProfileResponse(
                        user.getCustomer().getCity(),
                        user.getCustomer().getAddress(),
                        user.getCustomer().isFrequentCustomer()
                );
        EmployeeProfileResponse employee = user.getEmployee() == null ? null
                : new EmployeeProfileResponse(user.getEmployee().getPosition(), user.getEmployee().getPermissions());
        return new UserResponse(
                user.getId(), user.getNumberIdentification(), user.getFirstName(), user.getLastName(),
                user.getPhoneNumber(), user.getEmail(), user.getStatus(), user.getRole(), customer, employee,
                user.getCreatedAt(), user.getUpdatedAt()
        );
    }

    private ResponseStatusException duplicate(String field, String value) {
        return new ResponseStatusException(
                HttpStatus.CONFLICT, "Ya existe un usuario con " + field + " " + value
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
