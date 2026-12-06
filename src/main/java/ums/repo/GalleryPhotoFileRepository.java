package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.GalleryPhotoFile;

public interface GalleryPhotoFileRepository extends JpaRepository<GalleryPhotoFile, Long> {
}
