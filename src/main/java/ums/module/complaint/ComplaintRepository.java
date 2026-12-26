package ums.module.complaint;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    List<Complaint> findTop300ByOrderByCreatedAtDescIdDesc();

    List<Complaint> findTop300ByStatusOrderByCreatedAtDescIdDesc(Complaint.Status status);

    List<Complaint> findTop100ByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    long countByStatus(Complaint.Status status);
}
