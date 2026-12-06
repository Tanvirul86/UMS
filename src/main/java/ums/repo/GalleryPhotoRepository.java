package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ums.model.GalleryPhoto;

import java.util.List;

public interface GalleryPhotoRepository extends JpaRepository<GalleryPhoto, Long> {

    List<GalleryPhoto> findAllByOrderBySortOrderAscIdAsc();

    List<GalleryPhoto> findByOnDashboardTrueOrderBySortOrderAscIdAsc();

    @Query("select coalesce(max(p.sortOrder), 0) from GalleryPhoto p")
    int maxSortOrder();
}
