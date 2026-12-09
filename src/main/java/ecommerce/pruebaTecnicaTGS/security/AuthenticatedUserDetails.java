package ecommerce.pruebaTecnicaTGS.security;

import ecommerce.pruebaTecnicaTGS.model.User;
import ecommerce.pruebaTecnicaTGS.model.UserRole;
import ecommerce.pruebaTecnicaTGS.model.UserStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public final class AuthenticatedUserDetails implements UserDetails {

    private final Long userId;
    private final String email;
    private final String numberIdentification;
    private final String firstName;
    private final String lastName;
    private final String passwordHash;
    private final UserRole role;
    private final UserStatus status;

    public AuthenticatedUserDetails(User user) {
        this.userId = user.getId();
        this.email = user.getEmail();
        this.numberIdentification = user.getNumberIdentification();
        this.firstName = user.getFirstName();
        this.lastName = user.getLastName();
        this.passwordHash = user.getPasswordHash();
        this.role = user.getRole();
        this.status = user.getStatus();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return status == UserStatus.ACTIVE;
    }

    public Long getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getNumberIdentification() {
        return numberIdentification;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public UserRole getRole() {
        return role;
    }
}
