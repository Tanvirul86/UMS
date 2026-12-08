package ums.controller.master;

import ums.model.Rank;
import ums.service.RankService;
import edu.cmu.sphinx.api.LiveSpeechRecognizer;
import edu.cmu.sphinx.api.SpeechResult;
import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import ums.supplemental.Collective;

import jakarta.persistence.Convert;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import edu.cmu.sphinx.api.Configuration;

import java.io.IOException;

@Controller
@RequestMapping("rank")
public class RankController extends Collective {

    @Autowired
    private RankService rankService;

    @PreAuthorize("@userAuthorizationService.isAccess('rank','VIEW')")
    @GetMapping(value = {""})
    public String defaultIndex() {
        return "redirect:/rank/1";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('rank','VIEW')")
    @GetMapping(value = {"/{currentPage}", "/index/{currentPage}"})
    public String index(Model model, @PathVariable int currentPage) throws IOException {
        Page<Rank> page = rankService.findPage(Pageable(currentPage));
        model.addAttribute("RankList", page.getContent());
        model.addAttribute(Paging(model, page, currentPage, "/rank/"));
        Message("",false,model);
        return "master/rank/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('rank','ADD')")
    @GetMapping(value = "/create")
    public String create(Model model) {
        model.addAttribute("Rank", new Rank());
        model.addAttribute("mode", "create");
        Message("",false,model);
        return "master/rank/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('rank','ADD')")
    @PostMapping(value = "/create")
    public String save(@Valid @ModelAttribute("Rank") Rank rank, BindingResult bindingResult, Model model,HttpServletRequest request) {
        if (!bindingResult.hasErrors()) {
            try {
                this.rankService.save(rank);
                create(model);
                Message("Successfully Inserted "+rank.getEnName(),true,model);
                return "master/rank/form";
            }catch (Exception ex) {
                create(model);
                Message(ex.getCause().getCause().getMessage(),false,model);
                return "master/rank/form";
            }
        }
        return "master/rank/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('rank','EDIT')")
    @GetMapping(value = "/edit/{id}")
    public String edit(@PathVariable Long id, Model model) {
        try {
            Rank rank = this.rankService.findById(id);
            model.addAttribute("Rank", rank);
            model.addAttribute("mode", "edit");
            Message("",true, model);
            return "master/rank/form";

        } catch (Exception ex) {
            Page<Rank> page = rankService.findPage(Pageable(1));
            model.addAttribute("RankList", page.getContent());
            model.addAttribute(Paging(model, page, 1, "/rank/"));
            Message(ex.getCause().getCause().getMessage(),false, model);
            return "master/rank/index";
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('rank','EDIT')")
    @PostMapping(value = "/edit")
    public String update(@ModelAttribute("Rank") @Valid Rank rank, BindingResult bindingResult, Model model,HttpServletRequest request) {
        if (!bindingResult.hasErrors()) {
            try {
                HttpSession session = request.getSession();
//                obj = SetDefault(obj,2,session);
//                this.areaService.save(obj);
                this.rankService.save(rank);
                Message("Successfully Update "+rank.getEnName(),true,model);
                return "redirect:/rank";
            } catch (Exception ex) {
                model.addAttribute("RankList",rankService.findAll());
                Message(ex.getCause().getCause().getMessage(),false, model);
                return "master/rank/form";
            }
        }
        return "master/rank/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('rank','DELETE')")
    @PostMapping(value = "/delete/{id}")
    public String delete(@PathVariable Long id, Model model) {
        try {
            this.rankService.delete(id);
            Page<Rank> page = rankService.findPage(Pageable(1));
            model.addAttribute("RankList", page.getContent());
            model.addAttribute(Paging(model, page, 1, "/rank/"));
            Message("Successfully Deleted ",true,model);
            return "master/rank/index";
        } catch (Exception ex) {
            Page<Rank> page = rankService.findPage(Pageable(1));
            model.addAttribute("RankList", page.getContent());
            model.addAttribute(Paging(model, page, 1, "/rank/"));
            Message(ex.getCause().getCause().getMessage(),true,model);
            return "master/rank/index";
        }
    }


}