package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.Vehicle;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.VehicleService;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.util.List;

/**
 * Vehicle Management (menu url "vehicle"): VIEW = see vehicles and trips, EDIT = keep the register and the trips.
 */
@Controller
@RequestMapping("vehicle")
public class VehicleController {

    @Autowired
    private VehicleService vehicleService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('vehicle','VIEW')")
    @GetMapping
    public String index(@RequestParam(defaultValue = "vehicles") String tab, Model model) {
        List<Vehicle> list = vehicleService.all();
        model.addAttribute("tab", "trips".equals(tab) ? "trips" : "vehicles");
        model.addAttribute("vehicles", list);
        model.addAttribute("counts", VehicleService.counts(list));
        model.addAttribute("statuses", Vehicle.Status.values());
        model.addAttribute("openTrips", vehicleService.openTrips());
        model.addAttribute("closedTrips", "trips".equals(tab) ? vehicleService.closedTrips() : List.of());
        model.addAttribute("canEdit", authz.isAccess("vehicle", "EDIT"));
        return "vehicle/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('vehicle','EDIT')")
    @GetMapping({"/new", "/{id}/edit"})
    public String form(@PathVariable(required = false) Long id, Model model, RedirectAttributes redirect) {
        Vehicle v = id == null ? new Vehicle() : vehicleService.get(id).orElse(null);
        if (v == null) {
            redirect.addFlashAttribute("flash", "The vehicle no longer exists.");
            return "redirect:/vehicle";
        }
        model.addAttribute("vehicle", v);
        model.addAttribute("statuses", Vehicle.Status.values());
        return "vehicle/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('vehicle','EDIT')")
    @PostMapping("/save")
    public String save(@RequestParam(required = false) Long id, @RequestParam(required = false) String regNo,
                       @RequestParam(required = false) String vehType, @RequestParam(required = false) String makeModel,
                       @RequestParam(required = false) String driver, @RequestParam(required = false) Vehicle.Status status,
                       @RequestParam(required = false) String remarks, Model model, RedirectAttributes redirect) {
        String error = vehicleService.saveVehicle(id, regNo, vehType, makeModel, driver, status, remarks);
        if (error != null) {
            Vehicle v = new Vehicle();
            v.setId(id);
            v.setRegNo(regNo);
            v.setVehType(vehType);
            v.setMakeModel(makeModel);
            v.setDriver(driver);
            v.setStatus(status == null ? Vehicle.Status.AVAILABLE : status);
            v.setRemarks(remarks);
            model.addAttribute("vehicle", v);
            model.addAttribute("statuses", Vehicle.Status.values());
            model.addAttribute("error", error);
            return "vehicle/form";
        }
        return done(null, id == null ? "Vehicle added." : "Vehicle saved.", "vehicles", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('vehicle','EDIT')")
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        return done(vehicleService.deleteVehicle(id), "Vehicle deleted.", "vehicles", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('vehicle','EDIT')")
    @PostMapping("/trip/start")
    public String startTrip(@RequestParam(required = false) Long vehicleId, @RequestParam(required = false) String driver,
                            @RequestParam(required = false) String purpose, @RequestParam(required = false) String destination,
                            @RequestParam(required = false) Integer kmOut, RedirectAttributes redirect) {
        if (vehicleId == null) return done("Select a vehicle.", null, "trips", redirect);
        return done(vehicleService.startTrip(vehicleId, driver, purpose, destination, kmOut, currentName()), "Trip started.", "trips", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('vehicle','EDIT')")
    @PostMapping("/trip/{id}/close")
    public String closeTrip(@PathVariable Long id, @RequestParam(required = false) Integer kmIn, RedirectAttributes redirect) {
        return done(vehicleService.closeTrip(id, kmIn), "Vehicle back in.", "trips", redirect);
    }

    private String done(String error, String success, String tab, RedirectAttributes redirect) {
        redirect.addFlashAttribute("flash", error == null ? success : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/vehicle?tab=" + tab;
    }

    private String currentName() {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        return rank == null ? user.getFullName() : rank + " " + user.getFullName();
    }
}
