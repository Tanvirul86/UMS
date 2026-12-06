package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.UnitDocument;

import java.util.Optional;

public interface UnitDocumentRepository extends JpaRepository<UnitDocument, Long> {

    Optional<UnitDocument> findByCode(String code);
}
