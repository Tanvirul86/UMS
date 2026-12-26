package ums.auth.controller;

import ums.auth.model.Action;
import ums.auth.service.ActionService;
import ums.common.Collective;
import ums.common.Message;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;


@Controller
@RequestMapping("action")
public class ActionController extends Collective {

    @Autowired
    private ActionService actionService;

    @PreAuthorize("@userAuthorizationService.isAccess('action','VIEW')")
    @GetMapping(value = {"", "/", "/index"})
    public String index(Model model) {
        return "redirect:/action/1";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('action','VIEW')")
    @GetMapping(value = { "/{currentPage}", "/index/{currentPage}"})
    public String index(Model model, @PathVariable int currentPage) {
        Page<Action> actions = actionService.findAll(Pageable(currentPage));
        model.addAttribute("ActionList",actions.getContent());
        model.addAttribute("pageNumber",currentPage);
        model.addAttribute("totalElements",actions.getTotalElements());
        Paging(model, actions, currentPage, "/action/");
        Message("",false,model);
        return "auth/action/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('action','ADD')")
    @GetMapping(value = "/create")
    public String create(Model model) {
        model.addAttribute("Action", new Action());
        model.addAttribute("mode", "create");
        Message("",false,model);
        return "auth/action/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('action','ADD')")
    @PostMapping(value = "/create")
    public String save(@ModelAttribute("Action") @Valid Action action, Model model) {
            try {
                this.actionService.save(action);
                create(model);
                Message("Successfully Inserted "+action.getBnName()+".",true,model);
                return "auth/action/form";
            }catch (Exception ex) {
                create(model);
                Message(errorMessage(ex),false,model);
                return "auth/action/form";
            }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('action','EDIT')")
    @GetMapping(value = "/edit/{id}/{currentPage}")
    public String edit(@PathVariable Long id, @PathVariable int currentPage, Model model, HttpSession session) {
        try {
            Action action = this.actionService.findById(id);
            model.addAttribute("Action", action);
            model.addAttribute("mode", "edit");
            session.setAttribute("currentPage", currentPage);
            Message("",true, model);
            return "auth/action/form";

        } catch (Exception ex) {
            Message(errorMessage(ex),false, model);
            return "redirect:/action/" + currentPage;
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('action','EDIT')")
    @PostMapping(value = "/edit")
    public String update(@ModelAttribute("Action") @Valid Action action, Model model, HttpSession session) {
        try {
            this.actionService.save(action);
            model.addAttribute("Action",new Action());
            Message("Successfully Update "+action.getBnName()+".",true,model);
            Object currentPage = session.getAttribute("currentPage");
            return "redirect:/action/" + (currentPage == null ? 1 : currentPage);
        } catch (Exception ex) {
            model.addAttribute("mode", "edit");
            Message(errorMessage(ex),false, model);
            return "auth/action/form";
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('action','DELETE')")
    @PostMapping(value = "/delete/{id}/{currentPage}")
    public String delete(@PathVariable Long id, @PathVariable int currentPage, Model model) {
        try {
            this.actionService.delete(id);
            Message("Successfully Deleted.",true,model);
            return "redirect:/action/" + currentPage;
        } catch (Exception ex) {
            Message(errorMessage(ex),false,model);
            return "redirect:/action/" + currentPage;
        }
    }

}
