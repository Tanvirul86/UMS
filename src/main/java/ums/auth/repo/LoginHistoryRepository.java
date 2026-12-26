package ums.auth.repo;

import ums.auth.model.LoginHistory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LoginHistoryRepository extends JpaRepository<LoginHistory, Long> {

    /** Dashboard activity feed: latest logins (all users / one user). */
    List<LoginHistory> findTop8ByLoggedInTimeIsNotNullOrderByLoggedInTimeDesc();
    List<LoginHistory> findTop8ByActionByAndLoggedInTimeIsNotNullOrderByLoggedInTimeDesc(Long actionBy);
}
