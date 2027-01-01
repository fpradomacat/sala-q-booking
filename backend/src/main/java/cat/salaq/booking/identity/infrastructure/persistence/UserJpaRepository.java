package cat.salaq.booking.identity.infrastructure.persistence;

import cat.salaq.booking.identity.domain.Role;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface UserJpaRepository extends JpaRepository<UserEntity, UUID> {

    Optional<UserEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRole(Role role);

    @Query(
            """
            select u from UserEntity u
            where lower(u.email) like concat('%', :text, '%') or lower(concat(u.firstName, ' ', u.lastName)) like concat('%', :text, '%')
            order by u.email
            """)
    List<UserEntity> search(@Param("text") String text, Pageable page);

    @Query(
            """
            select u from UserEntity u
            where u.role = :role
              and (lower(u.email) like concat('%', :text, '%') or lower(concat(u.firstName, ' ', u.lastName)) like concat('%', :text, '%'))
            order by u.email
            """)
    List<UserEntity> searchByRole(@Param("text") String text, @Param("role") Role role, Pageable page);
}
