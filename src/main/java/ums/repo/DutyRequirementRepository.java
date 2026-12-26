package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.DutyRequirement;

public interface DutyRequirementRepository extends JpaRepository<DutyRequirement, Long> {
}
