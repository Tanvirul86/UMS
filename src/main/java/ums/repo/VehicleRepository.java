package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ums.model.Vehicle;

import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    List<Vehicle> findAllByOrderByVehTypeAscRegNoAsc();

    Optional<Vehicle> findByRegNoIgnoreCase(String regNo);
}
