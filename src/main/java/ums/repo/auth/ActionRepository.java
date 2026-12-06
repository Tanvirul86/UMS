package ums.repo.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ums.model.auth.Action;
import java.util.List;

@Repository
public interface ActionRepository extends JpaRepository<Action, Long> {
    List<Action> findByBnNameContaining(@Param("bnName") String bnName);
    List<Action> findByIsActiveTrue();
}
