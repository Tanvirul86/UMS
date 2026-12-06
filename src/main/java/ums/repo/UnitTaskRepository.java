package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.UnitTask;

import java.util.List;

public interface UnitTaskRepository extends JpaRepository<UnitTask, Long> {

    List<UnitTask> findTop200ByAssignedToOrderByCreatedAtDesc(Long assignedTo);

    List<UnitTask> findTop200ByCreatedByOrderByCreatedAtDesc(Long createdBy);

    List<UnitTask> findTop300ByOrderByCreatedAtDesc();

    long countByAssignedToAndStatusIn(Long assignedTo, List<UnitTask.Status> statuses);
}
