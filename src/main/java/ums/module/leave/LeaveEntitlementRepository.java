package ums.module.leave;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LeaveEntitlementRepository extends JpaRepository<LeaveEntitlement, Long> {

    Optional<LeaveEntitlement> findByLeaveType(LeaveApplication.Type leaveType);
}
