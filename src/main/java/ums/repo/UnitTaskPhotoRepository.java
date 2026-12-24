package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ums.model.UnitTaskPhoto;

import java.util.List;

public interface UnitTaskPhotoRepository extends JpaRepository<UnitTaskPhoto, Long> {

    /** Photo ids of a task, oldest first (the page loads the images by id). */
    @Query("select p.id from UnitTaskPhoto p where p.taskId = ?1 order by p.id")
    List<Long> findIdsByTaskId(Long taskId);
}
