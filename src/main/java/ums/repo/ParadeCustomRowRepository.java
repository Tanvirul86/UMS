package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ums.model.ParadeCustomRow;

import java.time.LocalDate;
import java.util.List;

public interface ParadeCustomRowRepository extends JpaRepository<ParadeCustomRow, Long> {

    List<ParadeCustomRow> findByStateDateOrderById(LocalDate stateDate);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from ParadeCustomRow r where r.stateDate = :date")
    int deleteByDate(@Param("date") LocalDate date);
}
