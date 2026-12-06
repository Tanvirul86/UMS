package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.Vehicle;
import ums.model.Vehicle.Status;
import ums.model.VehicleTrip;
import ums.repo.VehicleRepository;
import ums.repo.VehicleTripRepository;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The MT register: vehicles and their trips. A vehicle on an open trip is On Duty; closing the trip frees it. */
@Service
public class VehicleService {

    @Autowired
    private VehicleRepository vehicles;
    @Autowired
    private VehicleTripRepository trips;

    @Transactional(readOnly = true)
    public List<Vehicle> all() {
        return vehicles.findAllByOrderByVehTypeAscRegNoAsc();
    }

    @Transactional(readOnly = true)
    public Optional<Vehicle> get(Long id) {
        return id == null ? Optional.empty() : vehicles.findById(id);
    }

    /** How many vehicles are in each status, keyed by the status name ("AVAILABLE", ...). */
    public static Map<String, Long> counts(List<Vehicle> list) {
        Map<String, Long> counts = new java.util.LinkedHashMap<>();
        for (Status s : Status.values()) counts.put(s.name(), 0L);
        list.forEach(v -> counts.merge(v.getStatus().name(), 1L, Long::sum));
        return counts;
    }

    @Transactional(readOnly = true)
    public List<VehicleTrip> openTrips() {
        return trips.findByInAtIsNullOrderByOutAtAsc();
    }

    @Transactional(readOnly = true)
    public List<VehicleTrip> closedTrips() {
        return trips.findTop100ByInAtIsNotNullOrderByInAtDesc();
    }

    /** Adds (id null) or changes a vehicle. A vehicle on an open trip keeps On Duty. Returns an error or null. */
    @Transactional
    public String saveVehicle(Long id, String regNo, String vehType, String makeModel, String driver, Status status, String remarks) {
        String reg = clean(regNo), type = clean(vehType);
        if (reg == null || type == null) return "Reg no and type are required.";
        if (reg.length() > 40 || type.length() > 60) return "Reg no or type is too long.";
        String model = clean(makeModel), drv = clean(driver), rmk = clean(remarks);
        if ((model != null && model.length() > 100) || (drv != null && drv.length() > 100) || (rmk != null && rmk.length() > 300)) {
            return "A field is too long.";
        }
        Vehicle same = vehicles.findByRegNoIgnoreCase(reg).orElse(null);
        if (same != null && !same.getId().equals(id)) return "Another vehicle already has reg no " + reg + ".";
        Vehicle v = id == null ? new Vehicle() : vehicles.findById(id).orElse(null);
        if (v == null) return "The vehicle no longer exists.";
        boolean onTrip = v.getId() != null && trips.existsByVehicleIdAndInAtIsNull(v.getId());
        v.setRegNo(reg);
        v.setVehType(type);
        v.setMakeModel(model);
        v.setDriver(drv);
        v.setRemarks(rmk);
        v.setStatus(onTrip ? Status.ON_DUTY : (status == null || status == Status.ON_DUTY ? Status.AVAILABLE : status));
        v.setUpdatedAt(LocalDateTime.now());
        vehicles.save(v);
        return null;
    }

    /** Sends an available vehicle out. Returns an error or null. */
    @Transactional
    public String startTrip(Long vehicleId, String driver, String purpose, String destination, Integer kmOut, String authorizedBy) {
        Vehicle v = vehicles.findById(vehicleId).orElse(null);
        if (v == null) return "Select a vehicle.";
        if (v.getStatus() != Status.AVAILABLE) return v.getRegNo() + " is " + v.getStatus().getLabel() + ", not available.";
        String drv = clean(driver), why = clean(purpose), dest = clean(destination);
        if (drv == null || why == null) return "Driver and purpose are required.";
        if (drv.length() > 100 || why.length() > 200 || (dest != null && dest.length() > 150)) return "A field is too long.";
        if (kmOut != null && kmOut < 0) return "The km reading cannot be negative.";
        VehicleTrip t = new VehicleTrip();
        t.setVehicleId(v.getId());
        t.setRegNo(v.getRegNo());
        t.setDriver(drv);
        t.setPurpose(why);
        t.setDestination(dest);
        t.setKmOut(kmOut);
        t.setAuthorizedBy(authorizedBy);
        t.setOutAt(LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES));
        trips.save(t);
        v.setStatus(Status.ON_DUTY);
        v.setUpdatedAt(LocalDateTime.now());
        vehicles.save(v);
        return null;
    }

    /** Records the vehicle back in and makes it available again. Returns an error or null. */
    @Transactional
    public String closeTrip(Long tripId, Integer kmIn) {
        VehicleTrip t = trips.findById(tripId).orElse(null);
        if (t == null) return "Trip not found.";
        if (!t.isOpen()) return "This trip is already closed.";
        if (kmIn != null && t.getKmOut() != null && kmIn < t.getKmOut()) return "The km in (" + kmIn + ") cannot be less than the km out (" + t.getKmOut() + ").";
        t.setInAt(LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES));
        t.setKmIn(kmIn);
        trips.save(t);
        vehicles.findById(t.getVehicleId()).ifPresent(v -> {
            if (v.getStatus() == Status.ON_DUTY) v.setStatus(Status.AVAILABLE);
            v.setUpdatedAt(LocalDateTime.now());
            vehicles.save(v);
        });
        return null;
    }

    /** Removes a vehicle that is not on a trip (its trips stay in the log). */
    @Transactional
    public String deleteVehicle(Long id) {
        if (trips.existsByVehicleIdAndInAtIsNull(id)) return "Close the vehicle's trip before deleting it.";
        vehicles.findById(id).ifPresent(vehicles::delete);
        return null;
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.replaceAll("\\s+", " ").trim();
        return t.isEmpty() ? null : t;
    }
}
