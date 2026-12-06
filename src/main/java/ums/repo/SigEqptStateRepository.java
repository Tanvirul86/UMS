package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.SigEqptState;

import java.util.List;

public interface SigEqptStateRepository extends JpaRepository<SigEqptState, Long> {

    List<SigEqptState> findTop60ByOrderBySavedAtDescIdDesc();
}
