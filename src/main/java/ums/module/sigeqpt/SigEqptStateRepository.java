package ums.module.sigeqpt;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SigEqptStateRepository extends JpaRepository<SigEqptState, Long> {

    List<SigEqptState> findTop60ByOrderBySavedAtDescIdDesc();
}
