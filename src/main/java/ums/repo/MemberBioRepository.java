package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.MemberBio;

public interface MemberBioRepository extends JpaRepository<MemberBio, Long> {
}
