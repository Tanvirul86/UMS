package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.MemberInfo;

public interface MemberInfoRepository extends JpaRepository<MemberInfo, Long> {
}
