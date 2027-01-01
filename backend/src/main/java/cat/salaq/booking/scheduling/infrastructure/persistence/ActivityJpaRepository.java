package cat.salaq.booking.scheduling.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ActivityJpaRepository extends JpaRepository<ActivityEntity, UUID> {

    java.util.List<ActivityEntity> findByOwnerIdOrderByName(UUID ownerId);
}
