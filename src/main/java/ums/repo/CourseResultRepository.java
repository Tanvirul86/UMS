package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.CourseResult;

import java.util.Collection;
import java.util.List;

public interface CourseResultRepository extends JpaRepository<CourseResult, Long> {

    /** A member's course results, latest first. */
    List<CourseResult> findByUserIdOrderByCompletedOnDescIdDesc(Long userId);

    /** All results, latest first (Trg Clk list). */
    List<CourseResult> findTop300ByOrderByCompletedOnDescIdDesc();

    /** Results with these grades, latest first (dashboard: unit performers). */
    List<CourseResult> findTop20ByResultInOrderByCompletedOnDescIdDesc(Collection<CourseResult.Result> results);
}
