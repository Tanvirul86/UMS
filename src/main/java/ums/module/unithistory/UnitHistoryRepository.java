package ums.module.unithistory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UnitHistoryRepository extends JpaRepository<UnitHistory, Long> {

    Optional<UnitHistory> findFirstByOrderByIdAsc();
}
