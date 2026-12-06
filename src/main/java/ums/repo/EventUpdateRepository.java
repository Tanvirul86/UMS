package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.EventUpdate;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EventUpdateRepository extends JpaRepository<EventUpdate, Long> {

    Optional<EventUpdate> findByEventDate(LocalDate eventDate);

    List<EventUpdate> findTop30ByOrderByEventDateDesc();
}
