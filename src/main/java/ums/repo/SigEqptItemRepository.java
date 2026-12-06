package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import ums.model.SigEqptItem;

import java.util.List;

public interface SigEqptItemRepository extends JpaRepository<SigEqptItem, Long> {

    List<SigEqptItem> findByStateIdIsNullOrderBySectionAscSeqAsc();

    List<SigEqptItem> findByStateIdOrderBySectionAscSeqAsc(Long stateId);

    @Modifying
    @Query("delete from SigEqptItem i where i.stateId is null")
    void deleteLive();
}
