package ums.auth.controller;

import ums.auth.service.AccessService;
import ums.auth.service.ActionService;
import ums.auth.service.AuthRoleService;
import ums.auth.service.MenuService;
import ums.common.Collective;
import ums.common.Message;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequestMapping("access")
public class AccessController extends Collective {

    @Autowired
    private AccessService accessService;
    @Autowired
    private AuthRoleService authRoleService;
    @Autowired
    private ActionService actionService;
    @Autowired
    private MenuService menuService;

    @PreAuthorize("@userAuthorizationService.isAccess('access','VIEW')")
    @GetMapping(value = {"", "/", "/index"})
    public String index(Model model, HttpSession session) {
        model.addAttribute("RoleList",authRoleService.findAll());
        model.addAttribute("ActionList",actionService.findByIsActiveTrue());
        model.addAttribute("HeadList",this.menuService.findByIsActiveTrueAndPIdIsNullOrderByPriorityAsc());
        model.addAttribute("ChildList",this.menuService.findByIsActiveTrueAndPIdIsNotNullOrderByPriorityAsc());
        Message("",false,model);
        return "auth/access/index";
    }
}