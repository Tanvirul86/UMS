package ums.module.paradestate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ParadeEntryRepository extends JpaRepository<ParadeEntry, Long> {

    List<ParadeEntry> findByStateDate(LocalDate stateDate);

    boolean existsByRowKey(String rowKey);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from ParadeEntry e where e.stateDate = :date")
    int deleteByDate(@Param("date") LocalDate date);
}
