package pain.managment.authentication.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pain.managment.authentication.entity.User;
import pain.managment.authentication.enums.Role;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, String> {

    Optional<User> findByLogin(String login);

    Optional<User> findByPersonId(String personId);

    boolean existsByLogin(String login);

    boolean existsByPersonId(String personId);

    List<User> findByRole(Role role);

    List<User> findByActive(boolean active);
}
