package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.OfficerEntry;

import java.util.List;

public interface OfficerEntryRepository extends JpaRepository<OfficerEntry, Long> {

    List<OfficerEntry> findByStatusOrderBySeqAscIdAsc(OfficerEntry.Status status);

    List<OfficerEntry> findTop100ByStatusOrderByPostedOutOnDescIdDesc(OfficerEntry.Status status);

    boolean existsByBaNoIgnoreCaseAndStatusAndIdNot(String baNo, OfficerEntry.Status status, Long id);
}
