package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.UnitTaskUpdate;

import java.util.List;

public interface UnitTaskUpdateRepository extends JpaRepository<UnitTaskUpdate, Long> {

    List<UnitTaskUpdate> findByTaskIdOrderByCreatedAtAscIdAsc(Long taskId);
}
