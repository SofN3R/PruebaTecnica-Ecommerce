package ecommerce.pruebaTecnicaTGS.security;

import ecommerce.pruebaTecnicaTGS.model.User;
import ecommerce.pruebaTecnicaTGS.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public DatabaseUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String login = username == null ? "" : username.trim();
        Optional<User> user = userRepository.findByEmailIgnoreCase(login);
        if (user.isEmpty()) {
            user = userRepository.findByNumberIdentification(login);
        }
        return user.map(AuthenticatedUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("No se encontró la cuenta de usuario."));
    }
}
