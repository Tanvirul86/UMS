package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.UnitTask;

import java.util.List;

public interface UnitTaskRepository extends JpaRepository<UnitTask, Long> {

    List<UnitTask> findTop200ByAssignedToOrderByCreatedAtDesc(Long assignedTo);

    List<UnitTask> findTop200ByCreatedByOrderByCreatedAtDesc(Long createdBy);

    List<UnitTask> findTop300ByOrderByCreatedAtDesc();

    /** Every task of one member, newest first (performance report: the whole record, not only the latest 200). */
    List<UnitTask> findByAssignedToOrderByCreatedAtDesc(Long assignedTo);

    /** Active tasks past their due date whose overdue alert has not gone out. */
    List<UnitTask> findByStatusInAndDueDateBeforeAndOverdueAlertedOnIsNull(java.util.Collection<UnitTask.Status> statuses, java.time.LocalDate day);

    long countByAssignedToAndStatusIn(Long assignedTo, List<UnitTask.Status> statuses);
}
