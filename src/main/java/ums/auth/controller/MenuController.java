package ums.auth.controller;

import ums.auth.model.Menu;
import ums.auth.service.MenuService;
import ums.common.Collective;
import ums.common.Message;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
@RequestMapping("menu")
public class MenuController extends Collective {

    @Autowired
    private MenuService menuService;

    @PreAuthorize("@userAuthorizationService.isAccess('menu','VIEW')")
    @GetMapping(value = {"", "/", "/index"})
    public String index(Model model) {
        // Level 0: Modules (PId is null)
        List<Menu> moduleList = this.menuService.findByIsActiveTrueAndPIdIsNullOrderByPriorityAsc();
        
        // Level 1 & 2: Everything else
        List<Menu> allChildren = this.menuService.findByIsActiveTrueAndPIdIsNotNullOrderByPriorityAsc();

        // Identify which IDs have children (to show toggle buttons)
        Set<Long> idsWithChildren = allChildren.stream()
                .map(Menu::getPId)
                .collect(Collectors.toSet());
        
        // Add modules that have children
        moduleList.forEach(m -> {
            if (allChildren.stream().anyMatch(c -> c.getPId() != null && c.getPId().equals(m.getId()))) {
                idsWithChildren.add(m.getId());
            }
        });

        model.addAttribute("ModuleList", moduleList);
        model.addAttribute("AllChildren", allChildren);
        model.addAttribute("idsWithChildren", idsWithChildren);

        Message("", false, model);
        return "auth/menu/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('menu','VIEW')")
    @GetMapping(value = { "/{currentPage}", "/index/{currentPage}"})
    public String index(Model model, @PathVariable int currentPage) {
        // Redirect old paginated URLs to the tree view
        return "redirect:/menu";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('menu','ADD')")
    @GetMapping(value = "/create")
    public String create(Model model) {
        model.addAttribute("Menu", new Menu());
        
        List<Menu> allActive = menuService.findByIsActiveTrue();
        model.addAttribute("ModuleList", allActive.stream().filter(m -> m.getPId() == null).collect(Collectors.toList()));
        model.addAttribute("SubModuleList", allActive.stream().filter(m -> m.getPId() != null && allActive.stream().anyMatch(p -> p.getId().equals(m.getPId()) && p.getPId() == null)).collect(Collectors.toList()));
        
        model.addAttribute("mode", "create");
        Message("", false, model);
        return "auth/menu/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('menu','ADD')")
    @PostMapping(value = "/create")
    public String save(@ModelAttribute("Menu") @Valid Menu menu, Model model) {
        try {
            this.menuService.save(menu);
            create(model);
            Message("Successfully Inserted " + menu.getBnName() + ".", true, model);
            return "auth/menu/form";
        } catch (Exception ex) {
            create(model);
            Message(ex.getMessage(), false, model);
            return "auth/menu/form";
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('menu','EDIT')")
    @GetMapping(value = "/edit/{id}/{currentPage}")
    public String edit(@PathVariable Long id, @PathVariable int currentPage, Model model, HttpSession session) {
        try {
            List<Menu> allActive = menuService.findByIsActiveTrue();
            model.addAttribute("ModuleList", allActive.stream().filter(m -> m.getPId() == null).collect(Collectors.toList()));
            model.addAttribute("SubModuleList", allActive.stream().filter(m -> m.getPId() != null && allActive.stream().anyMatch(p -> p.getId().equals(m.getPId()) && p.getPId() == null)).collect(Collectors.toList()));
            
            Menu menu = this.menuService.findById(id);
            model.addAttribute("Menu", menu);
            model.addAttribute("mode", "edit");
            session.setAttribute("currentPage", currentPage);
            
            // For Level 2 menus, find the grandparent Module ID
            if (menu.getPId() != null && "menu".equals(menu.getMenuType())) {
                Menu parentSubModule = allActive.stream()
                        .filter(m -> m.getId().equals(menu.getPId()))
                        .findFirst().orElse(null);
                if (parentSubModule != null && parentSubModule.getPId() != null) {
                    model.addAttribute("parentModuleId", parentSubModule.getPId());
                }
            }
            Message("", true, model);
            return "auth/menu/form";

        } catch (Exception ex) {
            Message(ex.getMessage(), false, model);
            return "auth/menu/form";
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('menu','EDIT')")
    @PostMapping(value = "/edit")
    public String update(@ModelAttribute("Menu") @Valid Menu menu, Model model, HttpSession session) {
        try {
            this.menuService.save(menu);
            Message("Successfully Update "+menu.getBnName()+".",true,model);
            return "redirect:/menu/" + session.getAttribute("currentPage");
        } catch (Exception ex) {
            edit(menu.getId(),(Integer)session.getAttribute("currentPage"), model, session);
            Message(errorMessage(ex),false, model);
            return "auth/menu/form";
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('menu','DELETE')")
    @PostMapping(value = "/delete/{id}/{currentPage}")
    public String delete(@PathVariable Long id, @PathVariable int currentPage, Model model) {
        try {
            this.menuService.delete(id);
            return "redirect:/menu";
        } catch (Exception ex) {
            return "redirect:/menu";
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('menu','VIEW')")
    @GetMapping(value = "/user-guide")
    public String userGuide(Model model) {

        return "/dashboard/user-guide";
    }

}