package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.VehicleTrip;

import java.util.List;

public interface VehicleTripRepository extends JpaRepository<VehicleTrip, Long> {

    List<VehicleTrip> findByInAtIsNullOrderByOutAtAsc();

    List<VehicleTrip> findTop100ByInAtIsNotNullOrderByInAtDesc();

    boolean existsByVehicleIdAndInAtIsNull(Long vehicleId);
}
