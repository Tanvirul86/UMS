package ums.module.dutyallot;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DutyTypeRepository extends JpaRepository<DutyType, Long> {

    List<DutyType> findAllByOrderByIdAsc();
}
