package ums.auth.controller;

import ums.auth.model.AuthRole;
import ums.auth.model.AuthUser;
import ums.auth.service.AuthRoleService;
import ums.auth.service.AuthUserService;
import ums.common.Collective;
import ums.common.Message;
import ums.master.RankService;
import ums.module.task.UnitTaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

import javax.imageio.ImageIO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.sql.Timestamp;
import java.util.*;

@Controller
@RequestMapping("profile")
public class AuthUserController extends Collective {
    //region Autowired
    @Autowired
    private ums.module.manpower.CoyAccess coyAccess;
    @Autowired
    private AuthUserService authUserService;

    @Autowired
    private AuthRoleService authRoleService;

    @Autowired
    private RankService rankService;

    @Autowired
    private UnitTaskService unitTaskService;
    @Autowired
    private ums.module.task.TaskPerformanceService taskPerformanceService;
    @Autowired
    private ums.module.performance.CourseResultService courseResultService;
    //endregion

    @PreAuthorize("@userAuthorizationService.isAccess('profile','VIEW')")
    @GetMapping(value = {""})
    public String defaultIndex() {
        return "redirect:/profile/1";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('profile','VIEW')")
    @GetMapping(value = { "/{currentPage}", "/index/{currentPage}"})
    public String index(Model model, HttpSession session, @PathVariable int currentPage) {
//        model.addAttribute("AuthUserList", authUserService.findByCreatedBy((Long) session.getAttribute("userId")));

        Page<AuthUser> page = authUserService.findByCreatedBy(new Long(session.getAttribute("userId").toString()), Pageable(currentPage));
        if (page.getTotalElements()!=0){
            model.addAttribute("AuthUserList",page.getContent());
            model.addAttribute(Paging(model,page,currentPage,"/profile/"));
        }else{
            model.addAttribute("AuthUserList",page.getContent());

            model.addAttribute("start",1);
            model.addAttribute("end",5);
            model.addAttribute("currentPage",1);
            model.addAttribute("totalPages",5);
            model.addAttribute("totalItems",0);
            model.addAttribute("pagingURL","");
            model.addAttribute("serial",1*(2-1));
        }

        Message("", false, model);
        return "user/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('profile','ADD')")
    @GetMapping(value = "/create")
    public String create(Model model, HttpSession session) {
        model.addAttribute("AuthUser", new AuthUser());
//        roleList.remove(0);
        model.addAttribute("RoleList", roleList(session));
        model.addAttribute("selectedRoleId", selectedRoleId(null, session));
        model.addAttribute("coyList", ums.module.manpower.ManpowerService.COYS);

        model.addAttribute("mode", "create");
        Message("", false, model);
        return "user/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('profile','ADD')")
    @PostMapping(value = "/create")
    public String save(@ModelAttribute("AuthUser") AuthUser authUser, BindingResult bindingResult, @RequestParam(required = false) Long selectedRoleId, @RequestParam(required = false) String appointmentCoy, Model model, HttpSession session) {
        if (!bindingResult.hasErrors()) {
//            if((checkImage(authUser.getPhotos()) && session.getAttribute("roleId").toString().equals("2")) || (session.getAttribute("roleId").toString().equals("1"))) {
                try {
                    authUser.setId(null); // always a new record, never an overwrite of the id sent by the page
                    if (!hasText(authUser.getPassword())) {
                        create(model, session);
                        model.addAttribute("AuthUser", authUser);
                        Message("Enter a password.", false, model);
                        return "user/form";
                    }
                    authUser.setCreatedBy(new Long(session.getAttribute("userId").toString()));
                    authUser.setCreatedDate(new Timestamp(System.currentTimeMillis()));
                    authUser.setGender("MALE");

                    //region For Password
                    if (authUser.getPassword().equals(authUser.getRePassword())) {
                        authUser.setPassword(new BCryptPasswordEncoder().encode(authUser.getPassword()));
                    } else {
                        create(model, session);
                        model.addAttribute("AuthUser", authUser);
                        Message(authUser.getFullName() + " User is not Save. Because Password not match. Please Try Again.", false, model);
                        return "user/form";
                    }
                    //endregion

                    //region For Role
                    Set<AuthRole> chosenRoles = chosenRoles(session, selectedRoleId);
                    authUser.setAuthRoles(chosenRoles != null ? chosenRoles : new HashSet<>(Set.of(authRoleService.findById(3L))));
                    if (session.getAttribute("roleId").toString().equals("1")) {
                        authUser.setAppointmentId(null);
                    } else {
                        authUser.setOrganizationId(sessionOrganizationId(session));
                    }
                    //endregion

                    authUser.setOwnOrganizationParentId(0L);

                    if(new Long(session.getAttribute("roleId").toString()).compareTo(1L)!=0){
                        authUser.setOrganizationId(sessionOrganizationId(session));
                    }
                    this.authUserService.save(authUser);
                    if (appointmentCoy != null && authUser.getId() != null) coyAccess.setCoy(authUser.getId(), appointmentCoy);
                    create(model, session);
                    Message("Successfully Inserted. Welcome to " + authUser.getFullName() + " as a new Login User.", true, model);
                    return "user/form";
                } catch (Exception ex) {
                    create(model, session);
                    Message(ex.getCause().getCause().getMessage(), false, model);
                    return "user/form";
                }
//            }
//            else{
//                create(model, session);
//                Message("Not a Image", false, model);
//                return "user/form";
//            }
        }
        return "user/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('profile','EDIT')")
    @GetMapping(value = "/edit/{id}")
    public String edit(@PathVariable Long id, Model model, HttpSession session) {
        AuthUser authUser = requireManaged(id, session);
        try {
            model.addAttribute("AuthUser", authUser); // password inputs never render their value
//            List<AuthRole> roleList = authRoleService.findAll();
//            roleList.remove(0);
//            model.addAttribute("RoleList", roleList);

            model.addAttribute("RoleList", roleList(session));
            model.addAttribute("selectedRoleId", selectedRoleId(authUser, session));
            model.addAttribute("coyList", ums.module.manpower.ManpowerService.COYS);
            model.addAttribute("appointmentCoy", coyAccess.coyOf(authUser.getId()));


//            model.addAttribute("RankList", this.rankService.findAll());
//            model.addAttribute("ServiceList", this.dServiceService.findAll());
//            List<AuthRole> roleList = authRoleService.findAll();
//            roleList.remove(0);
//            model.addAttribute("RoleList",roleList);
            model.addAttribute("mode", "edit");
            Message("", true, model);
            return "user/form";

        } catch (Exception ex) {
            Message(ex.getCause().getCause().getMessage(), false, model);
            return "user/form";
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('profile','EDIT')")
    @PostMapping(value = "/edit")
    public String update(@ModelAttribute("AuthUser") AuthUser authUser, BindingResult bindingResult, @RequestParam(required = false) Long selectedRoleId, @RequestParam(required = false) String appointmentCoy, Model model, HttpSession session) {
//        if (!bindingResult.hasErrors()) {
//            if((checkImage(authUser.getPhotos()) && session.getAttribute("roleId").toString().equals("2")) || (session.getAttribute("roleId").toString().equals("1"))) {
                // Only the fields on the form are copied, so roles, lock state, owner etc. cannot be set by a crafted request.
                AuthUser user = requireManaged(authUser.getId(), session);
                boolean changePassword = hasText(authUser.getPassword()) || hasText(authUser.getRePassword());
                if (changePassword && (!hasText(authUser.getPassword()) || !authUser.getPassword().equals(authUser.getRePassword()))) {
                    edit(user.getId(), model, session);
                    Message(user.getFullName() + " User is not Update. Because Password not match. Please Try Again.", false, model);
                    return "user/form";
                }
                try {
                    user.setUsername(authUser.getUsername());
                    user.setFullName(authUser.getFullName());
                    user.setEmail(authUser.getEmail());
                    user.setMobile(authUser.getMobile());
                    user.setEnabled(authUser.getEnabled());
                    if (changePassword) { // left blank: keep the old password
                        user.setPassword(new BCryptPasswordEncoder().encode(authUser.getPassword()));
                        // a new password also lifts the failed-login lock
                        if (user.getFailedAttempt() > 3) user.setAccountLocked(false);
                        user.setFailedAttempt(0);
                    }
                    if (!user.getId().equals(currentUserId(session))) { // nobody changes their own role here
                        Set<AuthRole> chosenRoles = chosenRoles(session, selectedRoleId);
                        if (chosenRoles != null) {
                            user.setAuthRoles(chosenRoles);
                        }
                    }
                    this.authUserService.save(user);
                    if (appointmentCoy != null) coyAccess.setCoy(user.getId(), appointmentCoy);
                    edit(user.getId(), model, session);
                    Message("Successfully Update " + user.getFullName(), true, model);
                    return "user/form";
                } catch (Exception ex) {
                    model.addAttribute("RoleList", roleList(session));
                    model.addAttribute("selectedRoleId", selectedRoleId);
                    model.addAttribute("mode", "edit");
                    Message(errorMessage(ex), false, model);
                    return "user/form";
                }
//            }
//            else{
//                create(model, session);
//                Message("Not a Image", false, model);
//                return "user/form";
//            }
//        }
//        return "user/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('profile','DELETE')")
    @PostMapping(value = "/delete/{id}")
    public String delete(@PathVariable Long id, Model model, HttpSession session) {
        requireManaged(id, session);
        if (id.equals(currentUserId(session))) {
            throw new AccessDeniedException("You cannot delete your own account.");
        }
        try {
            this.authUserService.delete(id);
            index(model, session, 1);
            Message("Successfully Deleted ", true, model);
            return "user/index";
        } catch (Exception ex) {
            index(model, session, 1);
            Message(errorMessage(ex), false, model);
            return "user/index";
        }
    }

//    @PreAuthorize("hasAnyRole('ADMIN')")
//    @GetMapping(value = "/cpmapping")
//    public String mappingList(Model model) {
//        Object obj = authUserService.getCandidateMapList();
//        model.addAttribute("AuthUserList", obj);
//        Message("", false, model);
//        return "mapping/index";
//    }
//
//    @PreAuthorize("hasAnyRole('ADMIN')")
//    @GetMapping(value = "/cpmapping/create")
//    public String mapping(Model model) {
//        model.addAttribute("AuthUser", new AuthUser());
//        model.addAttribute("AuthUserList", this.authUserService.findAll());
//        model.addAttribute("PostList", this.postService.findAll());
//        model.addAttribute("mode", "create");
//        Message("", false, model);
//        return "mapping/form";
//    }
//
//    @PreAuthorize("hasAnyRole('ADMIN')")
//    @PostMapping(value = "/cpmapping/create")
//    public String save(@ModelAttribute("AuthUser") UserPost userPost, Model model, HttpSession session) {
//            try {
////                AuthUser authUser1 = this.authUserService.findById(authUser.getId());
////                if (authUser1!=null){
////                    authUser.setUsername(authUser1.getUsername());
////                    authUser.setFullName(authUser1.getFullName());
////                    authUser.setGender(authUser1.getGender());
////                    authUser.setServiceId(authUser1.getServiceId());
////                    authUser.setRankId(authUser1.getRankId());
////                    authUser.setEmail(authUser1.getEmail());
////                    authUser.setMobile(authUser1.getMobile());
////                    authUser.setNid(authUser1.getNid());
////                    authUser.setIsblock(authUser1.getIsblock());
////                    authUser.setEnabled(authUser1.getEnabled());
////                    authUser.setCredentialsExpired(authUser1.getCredentialsExpired());
////                    authUser.setPassword(authUser1.getPassword());
////                    authUser.setAccountLocked(authUser1.getAccountLocked());
////                    authUser.setAccountExpired(authUser1.getAccountExpired());
////                    authUser.setAuthRoles(authUser1.getAuthRoles());
////                }
////                this.authUserService.save(authUser);
//                this.userPostService.save(userPost);
//                create(model, session);
//                Message("Successfully Inserted. Welcome to " + this.authUserService.findById(userPost.getUserId()).getFullName() + " as a new Candidate.", true, model);
//                return "mapping/form";
//            } catch (Exception ex) {
//                mapping(model);
//                Message(ex.getCause().getCause().getMessage(), false, model);
//                return "mapping/form";
//            }
//    }


//    @PreAuthorize("hasAnyRole('ADMIN')")
//    @PostMapping(value = "/password")
//    public String password(@ModelAttribute("AuthUser") AuthUser authUser, Model model, HttpSession session) {
//        try {
//            BCryptPasswordEncoder bCryptPasswordEncoder = new BCryptPasswordEncoder();
//            AuthUser authUser1 = this.authUserService.findById(authUser.getId());
//            if (authUser.getRePassword()==authUser.getPostName())
//                authUser1.setPassword(bCryptPasswordEncoder.encode(authUser.getRePassword()));
//            this.authUserService.save(authUser);
//            create(model, session);
//            Message("Successfully Inserted. Welcome to " + authUser.getFullName() + " as a new Candidate.", true, model);
//            return "password";
//        } catch (Exception ex) {   }
//        return "login";
//    }

    @PreAuthorize("hasAnyRole('SUPERADMIN','ADMIN','ADJT','BSM','CSM','COY_COMD','USER','TRG_CLK')")
    @GetMapping(value = "/account/{id}")
    public String account(@PathVariable Long id, Model model, HttpSession session) {
        // this page shows the photo and signature: own profile only (it is only linked for that)
        if (!id.equals(currentUserId(session))) {
            throw new AccessDeniedException("Not your profile.");
        }
        try {
            AuthUser authUser = this.authUserService.findById(id);
            authUser.setOldPassword("");
            authUser.setPassword("");
            authUser.setRePassword("");
            model.addAttribute("AuthUser", authUser);
            model.addAttribute("RankList", this.rankService.findAll());
            model.addAttribute("mode", "account");
            model.addAttribute("photos", authUser.getPhotos());
            model.addAttribute("signature", authUser.getSignature());
            // own profile: the tasks given to this member (Task Management)
            Object me = session.getAttribute("userId");
            if (me != null && id.toString().equals(me.toString())) {
                model.addAttribute("myTasks", this.unitTaskService.assignedTo(id));
                // own overall performance (average of task ratings); never the rating of a single task
                this.taskPerformanceService.overall(id).ifPresent(r -> model.addAttribute("myPerformance", r));
                // own course results (entered by the Trg Clk; they count in the overall rating)
                model.addAttribute("myCourses", this.courseResultService.forUser(id));
            }
            Message("", true, model);
            return "master/profile/form";
        } catch (Exception ex) {
            Message(ex.getCause().getCause().getMessage(), false, model);
            return "master/profile/form";
        }
    }

    @PreAuthorize("hasAnyRole('SUPERADMIN','ADMIN','ADJT','BSM','CSM','COY_COMD','USER','TRG_CLK')")
    @PostMapping(value = "/account")
    public String updateAccount(@ModelAttribute("AuthUser") AuthUser authUser, BindingResult bindingResult, Model model, HttpSession session) {
        if (!bindingResult.hasErrors()) {
            if(checkImage(authUser.getPhotos())) {
                try {
                    if ( authUser.getId().compareTo(new Long(session.getAttribute("userId").toString()))!=0 ){
                        account(authUser.getId(), model, session);
                        Message("Successfully Update " + authUser.getFullName(), true, model);
                        return "master/profile/form";
                    }

                    if (authUser.getSignature() == null || authUser.getSignature().trim() == "" || authUser.getSignature().trim().isEmpty()) {
                        account(authUser.getId(), model, session);
                        Message("Please Upload Your Own Digital Signature." + authUser.getFullName(), false, model);
                        return "master/profile/form";
                    } else {

                        AuthUser user = this.authUserService.findById(authUser.getId());
                        user.setBaNo(authUser.getBaNo());
                        user.setRankId(authUser.getRankId());
                        user.setFullName(authUser.getFullName());
                        user.setPhotos(authUser.getPhotos());
                        user.setSignature(authUser.getSignature());

                        if (authUser.getPassword() != null && authUser.getPassword() != "") {
                            if (BCrypt.checkpw(authUser.getOldPassword(), user.getPassword())) {
                                if (authUser.getPassword().equals(authUser.getRePassword())) {
                                    user.setPassword(new BCryptPasswordEncoder().encode(authUser.getPassword()));
                                    this.authUserService.save(user);
                                }
                            }
                        } else {
                            this.authUserService.save(user);
                        }

                        account(authUser.getId(), model, session);
                        Message("Successfully Update " + authUser.getFullName(), true, model);
                        return "master/profile/form";
                    }
                } catch (Exception ex) {
                    account(authUser.getId(), model, session);
                    Message(ex.getCause().getCause().getMessage(), false, model);
                    return "master/profile/form";
                }
            }
            else{
                account(authUser.getId(), model, session);
                Message("Not a Image", false, model);
                return "master/profile/form";
            }
        }
        return "master/profile/form";
    }

    //region User Update For SUPERADMIN and ADMIN
    @PreAuthorize("hasAnyRole('SUPERADMIN','ADMIN')")
    @RequestMapping(value={"/user-list", "/user-list"}, method = { RequestMethod.GET,RequestMethod.POST })
    public String userList(@ModelAttribute("AuthUser") AuthUser authUser, Model model, HttpSession session) {
        try {
            List<AuthUser> authUserList = this.authUserService.findAll();
            List<AuthUser> users = new ArrayList<AuthUser>();
            if (authUser.getId()!=null)
                users.add(this.authUserService.findById(authUser.getId()));
            model.addAttribute("AuthUserList", authUserList);
            model.addAttribute("AuthUser", authUser);
            model.addAttribute("UserList", users);
            model.addAttribute("mode", "user-list");
            Message("", true, model);
            return "master/admin/user/index";
        } catch (Exception ex) {
            Message(ex.getCause().getCause().getMessage(), false, model);
            return "master/admin/user/index";
        }
    }

    @PreAuthorize("hasAnyRole('SUPERADMIN','ADMIN')")
    @GetMapping(value = "/user/{id}")
    public String user(@PathVariable Long id, Model model, HttpSession session) {
        try {
            model.addAttribute("RankList", this.rankService.findAll());
            model.addAttribute("AuthUser", this.authUserService.findById(id));
            model.addAttribute("mode", "user");
            Message("", true, model);
            return "master/admin/user/form";
        } catch (Exception ex) {
            Message(ex.getCause().getCause().getMessage(), false, model);
            return "master/admin/user/form";
        }
    }

    @PreAuthorize("hasAnyRole('SUPERADMIN','ADMIN')")
    @PostMapping(value = "/user")
    public String user(@ModelAttribute("AuthUser") AuthUser authUser, Model model, HttpSession session) {
        try {
            AuthUser user=this.authUserService.findById(authUser.getId());
            authUser.setGender(user.getGender());
            authUser.setCreatedDate(user.getCreatedDate());
            authUser.setCreatedBy(user.getCreatedBy());
            keepUnitFields(authUser, user);
            authUser.setAuthRoles(new HashSet<>(user.getAuthRoles())); // not on this form
            // the form shows the stored hash: anything else typed there is a new password
            if (!hasText(authUser.getPassword())) {
                authUser.setPassword(user.getPassword());
            } else if (!authUser.getPassword().equals(user.getPassword())) {
                authUser.setPassword(new BCryptPasswordEncoder().encode(authUser.getPassword()));
            }
            authUser = this.authUserService.save(authUser);
            user(authUser.getId(), model, session);
            model.addAttribute("mode", "user");
            Message("Successfully Update User Profile", true, model);
            return "master/admin/user/form";
        } catch (Exception ex) {
            Message(ex.getCause().getCause().getMessage(), false, model);
            return "master/admin/user/form";
        }
    }


    //endregion

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static Long currentUserId(HttpSession session) {
        return Long.valueOf(session.getAttribute("userId").toString());
    }

    /** SUPERADMIN (role id 1) and ADMIN (role id 2) have every permission. */
    private static boolean fullAccess(HttpSession session) {
        String roleId = session.getAttribute("roleId").toString();
        return roleId.equals("1") || roleId.equals("2");
    }

    /** The user to edit or delete: SUPERADMIN and ADMIN manage everyone, others only the users they created (the ones in their list). */
    private AuthUser requireManaged(Long id, HttpSession session) {
        AuthUser user = id == null ? null : this.authUserService.findById(id);
        if (user == null || !(fullAccess(session) || currentUserId(session).equals(user.getCreatedBy()))) {
            throw new AccessDeniedException("Not allowed to manage this user.");
        }
        return user;
    }

    /** Roles and login state are never taken from the request. */
    @InitBinder("AuthUser")
    public void protectFields(WebDataBinder binder) {
        binder.setDisallowedFields("authRoles*", "failedAttempt*", "lastFailedAt", "createdBy", "createdDate");
    }

    /** Roles the signed-in user may give on the user form: SUPERADMIN and ADMIN also give ADMIN; everyone gives ADJT, BSM, CSM, COY_COMD, TRG_CLK, ADMIN_NCO, USER. */
    private List<AuthRole> roleList(HttpSession session) {
        boolean superAdmin = fullAccess(session);
        List<AuthRole> roleList = new ArrayList<>();
        for (AuthRole role : authRoleService.findAll()) {
            String authority = role.getAuthority() == null ? "" : role.getAuthority().trim().toUpperCase(java.util.Locale.ROOT);
            if (authority.equals("USER") || authority.equals("ADJT") || authority.equals("BSM") || authority.equals("CSM")
                    || authority.equals("COY_COMD") || authority.equals("TRG_CLK") || authority.equals("ADMIN_NCO")
                    || (superAdmin && authority.equals("ADMIN"))) {
                roleList.add(role);
            }
        }
        return roleList;
    }

    /**
     * The role picked on the user form, if the signed-in user may give it; otherwise the old default
     * (SUPERADMIN creates ADMIN, ADMIN creates USER), or null to keep what the form bound.
     */
    private Set<AuthRole> chosenRoles(HttpSession session, Long selectedRoleId) {
        if (selectedRoleId != null) {
            for (AuthRole role : roleList(session)) {
                if (role.getId().equals(selectedRoleId)) {
                    return new HashSet<>(Set.of(role));
                }
            }
        }
        String roleId = session.getAttribute("roleId").toString();
        if (roleId.equals("2")) {
            return new HashSet<>(Set.of(authRoleService.findById(3L)));
        }
        if (roleId.equals("1")) {
            return new HashSet<>(Set.of(authRoleService.findById(2L)));
        }
        return null;
    }

    /** Role to preselect on the user form: the user's current role, else what a new user gets by default. */
    private Long selectedRoleId(AuthUser user, HttpSession session) {
        if (user != null && user.getAuthRoles() != null && !user.getAuthRoles().isEmpty()) {
            return getUserRole(user.getAuthRoles()).getId();
        }
        return session.getAttribute("roleId").toString().equals("1") ? 2L : 3L;
    }

    private static Long sessionOrganizationId(HttpSession session) {
        Object organizationId = session.getAttribute("organizationId");
        return organizationId == null ? null : Long.valueOf(organizationId.toString());
    }

    /** The user forms no longer have the organization / appointment fields: keep what the user already had. */
    private static void keepUnitFields(AuthUser target, AuthUser saved) {
        if (target.getOrganizationId() == null) {
            target.setOrganizationId(saved.getOrganizationId());
        }
        if (target.getOwnOrganizationId() == null) {
            target.setOwnOrganizationId(saved.getOwnOrganizationId());
        }
        if (target.getAppointmentId() == null) {
            target.setAppointmentId(saved.getAppointmentId());
        }
        if (target.getOwnOrganizationParentId() == null) {
            target.setOwnOrganizationParentId(saved.getOwnOrganizationParentId());
        }
    }

    /*private boolean checkImage(String photo){
        //Boolean isSucess=false;

        try {
            String data=photo;
            String base64Image = data.split(",")[1];
            byte[] imageBytes = javax.xml.bind.DatatypeConverter.parseBase64Binary(base64Image);
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(imageBytes));
            if (img!=null) {
                return true;
            }
        }catch (Exception ex){
            return false;
        }

//        int length = photo.length();
//        photo = photo.replace("data:image/jpeg;base64","");
//        photo = photo.replace("data:image/png;base64","");
//        if(length!=photo.length()){
//            isSucess=true;
//        }



        return false;
    }*/
    private boolean checkImage(String photo) {

        try {
            if (photo == null || photo.isBlank()) {
                return false;
            }

            String base64Image = photo.contains(",")
                    ? photo.substring(photo.indexOf(",") + 1)
                    : photo;

            byte[] imageBytes =
                    Base64.getDecoder().decode(base64Image);

            BufferedImage img =
                    ImageIO.read(
                            new ByteArrayInputStream(imageBytes)
                    );

            return img != null;

        } catch (Exception ex) {
            return false;
        }
    }

}