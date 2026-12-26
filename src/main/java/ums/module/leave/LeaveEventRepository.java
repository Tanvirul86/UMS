package ums.module.leave;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ums.module.leave.LeaveEvent.Kind;
import ums.module.leave.LeaveEvent.State;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LeaveEventRepository extends JpaRepository<LeaveEvent, Long> {

    /** An application's history, oldest first. */
    List<LeaveEvent> findByLeaveIdOrderByCreatedAtAscIdAsc(Long leaveId);

    List<LeaveEvent> findByLeaveIdIn(Collection<Long> leaveIds);

    /** Requests waiting for a decision (only requests are ever PENDING), oldest first. */
    List<LeaveEvent> findByStateOrderByCreatedAtAscIdAsc(State state);

    long countByState(State state);

    List<LeaveEvent> findByLeaveIdAndState(Long leaveId, State state);

    /**
     * The leave a request belongs to, without loading the request: lock the leave first (lockById), then load the
     * request, so that it is read after any decision another approver has just committed.
     */
    @Query("select e.leaveId from LeaveEvent e where e.id = :id")
    Optional<Long> leaveIdOf(@Param("id") Long id);

    /** The latest joining confirmations (history). */
    List<LeaveEvent> findTop100ByKindOrderByCreatedAtDescIdDesc(Kind kind);
}
