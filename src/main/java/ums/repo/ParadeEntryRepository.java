package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ums.model.ParadeEntry;

import java.time.LocalDate;
import java.util.List;

public interface ParadeEntryRepository extends JpaRepository<ParadeEntry, Long> {

    List<ParadeEntry> findByStateDate(LocalDate stateDate);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from ParadeEntry e where e.stateDate = :date")
    int deleteByDate(@Param("date") LocalDate date);
}
