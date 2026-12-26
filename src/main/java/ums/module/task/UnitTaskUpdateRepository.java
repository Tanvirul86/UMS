package ums.module.task;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UnitTaskUpdateRepository extends JpaRepository<UnitTaskUpdate, Long> {

    List<UnitTaskUpdate> findByTaskIdOrderByCreatedAtAscIdAsc(Long taskId);
}
