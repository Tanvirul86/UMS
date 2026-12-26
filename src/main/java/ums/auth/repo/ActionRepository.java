package ums.auth.repo;

import ums.auth.model.Action;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ActionRepository extends JpaRepository<Action, Long> {
    List<Action> findByBnNameContaining(@Param("bnName") String bnName);
    List<Action> findByIsActiveTrue();
}
