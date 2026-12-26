package ums.dashboard;

import ums.auth.model.AuthRole;
import ums.auth.model.AuthUser;
import ums.auth.model.LoginHistory;
import ums.auth.service.AuthUserService;
import ums.auth.service.LoginHistoryService;
import ums.common.Collective;
import ums.common.Message;
import ums.common.RequestService;
import ums.master.RankService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.*;
import java.sql.Timestamp;
import java.util.*;

@Controller
public class  Home extends Collective {

    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private RankService rankService;
    @Autowired
    private RequestService requestService;
    @Autowired
    private LoginHistoryService loginHistoryService;
    @Autowired
    private DashboardService dashboardService;

    @RequestMapping(value = {"/", "/login", "/compatibilityError"}, method = RequestMethod.GET)
    public String login(Model model, String error, String logout, HttpServletRequest request, HttpSession session, HttpServletResponse response) {
        if (error != null)
            model.addAttribute("errorMessage", request.getSession().getAttribute("SPRING_SECURITY_LAST_EXCEPTION"));

        if (logout != null) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            new SecurityContextLogoutHandler().logout(request, response, auth);
            LoggedOut(session);
            model.addAttribute("message", "You have been logged out successfully.");
        }

        return "login";
//        return "redirect:" + "https://slcdemo.itdte.net/home";
    }

    @RequestMapping(value="/logout", method = RequestMethod.GET)
    public String logoutPage (Model model, HttpServletRequest request, HttpServletResponse response, HttpSession session) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth.getName()=="anonymousUser"){
//            return "compatibilityError";
            return "login";
        }
        if (auth != null){
            new SecurityContextLogoutHandler().logout(request, response, auth);
            LoggedOut(session);
            model.addAttribute("message", "You have been logged out successfully.");
        }

//        return "redirect:" + "https://slcdemo.itdte.net/home";
//        return "redirect:/login";
        return "login";
    }

    @RequestMapping(value = "/main", method = RequestMethod.GET)
    public String welcome(Model model, HttpSession cmSession,HttpServletResponse response, HttpServletRequest request) throws IOException {

        //region TEST Area
        //        HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes())
//                .getRequest();
//        Map<String,String> map = requestService.getIPAndMac();
////        System.out.println(">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>> "+requestService.getClientIp(request));
//        System.out.println(map.get("MAC")+">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>> "+map.get("IP"));



        //endregion



        String userName = SecurityContextHolder.getContext().getAuthentication().getName();
        AuthUser user = authUserService.findByUsername(userName);

//        cmSession.setAttribute("base","https://vapt3.itdte.net");
        cmSession.setAttribute("base",request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort() + request.getContextPath());

        cmSession.setAttribute("photos",user.getPhotos());

        cmSession.setAttribute("userName",user.getFullName());
        // shown in the top bar / sidebar user card: "Maj" + name, and the appointment ("Unit Adjutant")
        cmSession.setAttribute("userRank", dashboardService.rankLabel(user.getRankId()));
        cmSession.setAttribute("userDesignation", dashboardService.designation(user));
        for (AuthRole rol:user.getAuthRoles()) {
            cmSession.setAttribute("roleId",rol.getId());
            break;
        }

        cmSession.setAttribute("userId",user.getId());
        cmSession.setAttribute("userBA",user.getBaNo());
        cmSession.setAttribute("userEmail",user.getEmail());
        cmSession.setAttribute("organizationId",user.getOrganizationId());
        cmSession.setAttribute("ownOrganizationId",user.getOwnOrganizationId());
        cmSession.setAttribute("appointmentId",user.getAppointmentId());

        Collective.pageContentSize=25;

        // /main is also the Dashboard link: record the login once per session, not on every visit
        if (cmSession.getAttribute("isLoggedId") == null)
            LoggedIn(cmSession);

        DashboardStats dash = dashboardService.build(user);
        model.addAttribute("dash", dash);
        model.addAttribute("bodyClass", "ums-dash-page");
        return "dashboard";
    }

    // Target of ConfigAuth's accessDeniedPage("/access-denied"); previously there was no route behind it.
    @RequestMapping(value = "/access-denied")
    public String accessDenied(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        return "error/403";
    }

    @RequestMapping(value = "/redirect", method = RequestMethod.GET)
    public String redirect(@ModelAttribute("AuthUser") AuthUser authUser, Model model, HttpSession session) {
        try {
            if (authUser.getSignature()==null){
                AuthUser auth = this.authUserService.findById(new Long(session.getAttribute("userId").toString()));
                model.addAttribute("AuthUser", auth);
                model.addAttribute("RankList", this.rankService.findAll());
                model.addAttribute("mode", "password");
                model.addAttribute("photos", authUser.getPhotos());
                model.addAttribute("signature", authUser.getSignature());
                Message("Please Change Your Default Password And Give Necessary Information.",true,model);
                return "password";
            }
        } catch (Exception ex) {
            Message(ex.getCause().getCause().getMessage(),false,model);
            return "password";
        }
        return "password";
    }


    /**
     * First-login profile page (/redirect) submit. Saves the profile fields; when a password is entered it must be
     * correct (old) and confirmed, at least 6 characters. Photo and signature are optional. On success the user goes
     * to the dashboard; once the password has been changed the page no longer opens after login.
     */
    @RequestMapping(value = "/password", method = RequestMethod.POST)
    public String password(@ModelAttribute("AuthUser") AuthUser authUser, Model model, HttpSession session) {
        Object userId = session.getAttribute("userId");
        if (userId == null) {
            return "redirect:/login";
        }
        AuthUser auth = this.authUserService.findById(Long.valueOf(userId.toString()));

        String oldPassword = authUser.getOldPassword();
        String newPassword = authUser.getPassword();
        String rePassword = authUser.getRePassword();
        boolean changePassword = hasText(oldPassword) || hasText(newPassword) || hasText(rePassword);
        String error = null;
        if (!hasText(authUser.getFullName())) {
            error = "Enter your name.";
        } else if (changePassword) {
            if (!hasText(oldPassword) || !BCrypt.checkpw(oldPassword, auth.getPassword())) {
                error = "The old password is not correct.";
            } else if (!hasText(newPassword) || newPassword.length() < 6) {
                error = "The new password must be at least 6 characters.";
            } else if (!newPassword.equals(rePassword)) {
                error = "The new password and the confirmation do not match.";
            } else if (newPassword.equals(oldPassword)) {
                error = "Choose a new password that is different from the old one.";
            }
        }
        if (error != null) {
            authUser.setId(auth.getId());
            authUser.setOldPassword("");
            authUser.setPassword("");
            authUser.setRePassword("");
            model.addAttribute("AuthUser", authUser);
            model.addAttribute("RankList", this.rankService.findAll());
            model.addAttribute("mode", "password");
            Message(error, false, model);
            return "password";
        }

        if (hasText(authUser.getBaNo())) auth.setBaNo(authUser.getBaNo().trim());
        if (authUser.getRankId() != null) auth.setRankId(authUser.getRankId());
        auth.setFullName(authUser.getFullName().trim());
        if (hasText(authUser.getPhotos())) auth.setPhotos(authUser.getPhotos());
        if (hasText(authUser.getSignature())) auth.setSignature(authUser.getSignature());
        if (changePassword) {
            auth.setPassword(new BCryptPasswordEncoder().encode(newPassword));
            if (auth.getSignature() == null) {
                auth.setSignature(""); // marks the first-login step as done (AuthenticationSuccessHandlerImpl)
            }
        }
        this.authUserService.save(auth);

        session.setAttribute("userName", auth.getFullName());
        session.setAttribute("photos", auth.getPhotos());
        session.setAttribute("userRank", dashboardService.rankLabel(auth.getRankId()));
        return "redirect:/main";
    }

    private static boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }


    private void LoggedIn(HttpSession session){
        try{
            Map<String,String> map = requestService.getIPAndMac();

            LoginHistory loginHistory = new LoginHistory();
            loginHistory.setIP(map.get("IP"));
            loginHistory.setMAC(map.get("MAC"));
            loginHistory.setLoggedInTime(new Timestamp(System.currentTimeMillis()));
            loginHistory.setActionBy(new Long(session.getAttribute("userId").toString()));
            Object organizationId = session.getAttribute("organizationId");
            loginHistory.setOrganizationId(organizationId == null ? null : Long.valueOf(organizationId.toString()));
            loginHistory.setLogged(true);
            LoginHistory logged = this.loginHistoryService.save(loginHistory);
            session.setAttribute("isLoggedId",logged.getId());
        }catch (Exception ex){
            System.out.println("History Block Logged In Error.");
        }
    }

    private void LoggedOut(HttpSession session){
        try{
            LoginHistory loginHistory = this.loginHistoryService.findById(new Long(session.getAttribute("isLoggedId").toString()));
            loginHistory.setLoggedOutTime(new Timestamp(System.currentTimeMillis()));
            loginHistory.setLogged(false);
            this.loginHistoryService.save(loginHistory);
        }catch (Exception ex){
            System.out.println("History Block Logged Out Error.");
        }
    }

}
