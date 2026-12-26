package ums.auth.controller;

import ums.auth.model.AuthRole;
import ums.auth.service.AuthRoleService;
import ums.auth.service.AuthUserService;
import ums.common.Collective;
import ums.common.Message;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("role")
public class RoleController extends Collective {

    @Autowired
    private AuthRoleService authRoleService;
    @Autowired
    private AuthUserService authUserService;

    @PreAuthorize("@userAuthorizationService.isAccess('role','VIEW')")
    @GetMapping(value = {"", "/", "/index"})
    public String index(Model model) {
        model.addAttribute("RoleList",authRoleService.findAll());
        Message("",false,model);
        return "auth/role/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('role','ADD')")
    @GetMapping(value = "/create")
    public String create(Model model) {
        model.addAttribute("Role", new AuthRole());
        model.addAttribute("mode", "create");
        Message("",false,model);
        return "auth/role/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('role','ADD')")
    @PostMapping(value = "/create")
    public String save(@ModelAttribute("Role") AuthRole authRole, Model model) {
        try {
            this.authRoleService.save(authRole);
            create(model);
            Message("Successfully Inserted "+authRole.getBnAuthority()+".",true,model);
            return "auth/role/form";
        } catch (Exception ex) {
            create(model);
            Message(errorMessage(ex),false,model);
            return "auth/role/form";
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('role','EDIT')")
    @GetMapping(value = "/edit/{id}")
    public String edit(@PathVariable Long id, Model model) {
        try {
            AuthRole authRole = this.authRoleService.findById(id);
            model.addAttribute("Role", authRole);
            model.addAttribute("mode", "edit");
            Message("",true, model);
            return "auth/role/form";

        } catch (Exception ex) {
            model.addAttribute("RoleList", authRoleService.findAll());
            Message(errorMessage(ex),false, model);
            return "auth/role/index";
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('role','EDIT')")
    @PostMapping(value = "/edit")
    public String update(@ModelAttribute("Role") AuthRole authRole, Model model) {
        try {
            AuthRole existing = this.authRoleService.findById(authRole.getId());
            existing.setAuthority(authRole.getAuthority());
            existing.setBnAuthority(authRole.getBnAuthority());
            existing.setIsActive(authRole.getIsActive());
            this.authRoleService.save(existing);
            edit(authRole.getId(), model);
            Message("Successfully Update "+authRole.getBnAuthority()+".",true,model);
            return "auth/role/form";
        } catch (Exception ex) {
            model.addAttribute("Role", authRole);
            model.addAttribute("mode", "edit");
            Message(errorMessage(ex),false, model);
            return "auth/role/form";
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('role','DELETE')")
    @PostMapping(value = "/delete/{id}")
    public String delete(@PathVariable Long id, Model model) {
        try {
            this.authRoleService.delete(id);
            model.addAttribute("RoleList",authRoleService.findAll());
            Message("Successfully Deleted.",true,model);
            return "auth/role/index";
        } catch (Exception ex) {
            model.addAttribute("RoleList",authRoleService.findAll());
            Message(errorMessage(ex),false,model);
            return "auth/role/index";
        }
    }

}
