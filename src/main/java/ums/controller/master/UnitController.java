package ums.controller.master;

import ums.model.Unit;
import ums.service.UnitService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import ums.supplemental.Collective;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import java.io.IOException;

@Controller
@RequestMapping("unit")
public class UnitController extends Collective {

    @Autowired
    private UnitService unitService;

    @PreAuthorize("@userAuthorizationService.isAccess('unit','VIEW')")
    @GetMapping(value = {""})
    public String defaultIndex() {
        return "redirect:/unit/1";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit','VIEW')")
    @GetMapping(value = {"/{currentPage}", "/index/{currentPage}"})
    public String index(Model model, @PathVariable int currentPage) throws IOException {
        Page<Unit> page = unitService.findPage(Pageable(currentPage));
        model.addAttribute("UnitList", page.getContent());
        model.addAttribute(Paging(model, page, currentPage, "/unit/"));
        Message("",false,model);
        return "master/unit/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit','ADD')")
    @GetMapping(value = "/create")
    public String create(Model model) {
        model.addAttribute("Unit", new Unit());
        model.addAttribute("mode", "create");
        Message("",false,model);
        return "master/unit/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit','ADD')")
    @PostMapping(value = "/create")
    public String save(@Valid @ModelAttribute("Unit") Unit unit, BindingResult bindingResult, Model model,HttpServletRequest request) {
        if (!bindingResult.hasErrors()) {
            try {
                this.unitService.save(unit);
                create(model);
                Message("Successfully Inserted "+unit.getEnName(),true,model);
                return "master/unit/form";
            }catch (Exception ex) {
                create(model);
                Message(ex.getCause().getCause().getMessage(),false,model);
                return "master/unit/form";
            }
        }
        return "master/unit/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit','EDIT')")
    @GetMapping(value = "/edit/{id}")
    public String edit(@PathVariable Long id, Model model) {
        try {
            Unit unit = this.unitService.findById(id);
            model.addAttribute("Unit", unit);
            model.addAttribute("mode", "edit");
            Message("",true, model);
            return "master/unit/form";

        } catch (Exception ex) {
            Page<Unit> page = unitService.findPage(Pageable(1));
            model.addAttribute("UnitList", page.getContent());
            model.addAttribute(Paging(model, page, 1, "/unit/"));
            Message(ex.getCause().getCause().getMessage(),false, model);
            return "master/unit/index";
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit','EDIT')")
    @PostMapping(value = "/edit")
    public String update(@ModelAttribute("Unit") @Valid Unit unit, BindingResult bindingResult, Model model,HttpServletRequest request) {
        if (!bindingResult.hasErrors()) {
            try {
                HttpSession session = request.getSession();
                this.unitService.save(unit);
                Message("Successfully Update "+unit.getEnName(),true,model);
                return "redirect:/unit";
            } catch (Exception ex) {
                model.addAttribute("UnitList",unitService.findAll());
                Message(ex.getCause().getCause().getMessage(),false, model);
                return "master/unit/form";
            }
        }
        return "master/unit/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit','DELETE')")
    @PostMapping(value = "/delete/{id}")
    public String delete(@PathVariable Long id, Model model) {
        try {
            this.unitService.delete(id);
            Page<Unit> page = unitService.findPage(Pageable(1));
            model.addAttribute("UnitList", page.getContent());
            model.addAttribute(Paging(model, page, 1, "/unit/"));
            Message("Successfully Deleted ",true,model);
            return "master/unit/index";
        } catch (Exception ex) {
            Page<Unit> page = unitService.findPage(Pageable(1));
            model.addAttribute("UnitList", page.getContent());
            model.addAttribute(Paging(model, page, 1, "/unit/"));
            Message(ex.getCause().getCause().getMessage(),true,model);
            return "master/unit/index";
        }
    }


}
