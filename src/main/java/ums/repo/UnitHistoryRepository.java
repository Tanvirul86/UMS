package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.UnitHistory;

import java.util.Optional;

public interface UnitHistoryRepository extends JpaRepository<UnitHistory, Long> {

    Optional<UnitHistory> findFirstByOrderByIdAsc();
}
