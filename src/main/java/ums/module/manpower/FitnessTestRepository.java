package ums.module.manpower;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FitnessTestRepository extends JpaRepository<FitnessTest, Long> {

    List<FitnessTest> findByYearAndTest(Integer year, FitnessTest.Test test);

    List<FitnessTest> findByUserIdOrderByYearDesc(Long userId);

    Optional<FitnessTest> findByUserIdAndYearAndTest(Long userId, Integer year, FitnessTest.Test test);
}
