package ums.module.unitdocument;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UnitDocumentRepository extends JpaRepository<UnitDocument, Long> {

    Optional<UnitDocument> findByCode(String code);
}
