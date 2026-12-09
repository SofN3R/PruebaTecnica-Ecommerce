package ecommerce.pruebaTecnicaTGS.repository;

import ecommerce.pruebaTecnicaTGS.model.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByNumberIdentification(String numberIdentification);

    boolean existsByNumberIdentificationAndIdNot(String numberIdentification, Long id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByNumberIdentification(String numberIdentification);

    @EntityGraph(attributePaths = {"customer", "employee"})
    List<User> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = {"customer", "employee"})
    @Query("select u from User u where u.id = :id")
    Optional<User> findDetailedById(@Param("id") Long id);
}
