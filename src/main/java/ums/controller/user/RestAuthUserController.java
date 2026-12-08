package ums.controller.user;

import ums.model.auth.Access;
import ums.service.auth.AccessService;
import ums.service.auth.MenuService;
import ums.supplemental.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import ums.supplemental.Collective;

import jakarta.servlet.http.HttpSession;
import java.sql.Timestamp;
import java.util.List;

/** JSON endpoints of the Access screen (role permissions). */
@RestController
@CrossOrigin(origins = "https://vapt3.itdte.net/")
@RequestMapping("com")
public class RestAuthUserController extends Collective {
    @Autowired
    private HttpSession session;
    @Autowired
    private MenuService menuService;
    @Autowired
    private AccessService accessService;


    //region Access Controller
    @PreAuthorize("@userAuthorizationService.isAccess('access','VIEW')")
    @GetMapping(value = "/access/{id}")
    public Response access(@PathVariable Long id) { // id = RoleID
        try {
            List<Access> accessList = this.accessService.findByRoleIdAndStatusTrueOrderByFormIdAsc(id);

            if (accessList != null) {
                return new Response("Done", accessList);
            } else if (accessList == null) {
                return new Response("Done", "Data is not found.");
            }
            return new Response("Error", "");

        } catch (Exception ex) {
            Response response = new Response("Error", errorMessage(ex));
            return response;
        }
    }

    /*
     * The Access screen only exposes 'access'/VIEW, and it is the tool that grants every other
     * permission, so saving a grant requires the same permission as opening the screen.
     * The stored url is the plain menu url; the action is kept in action_id.
     *
     * One row per (role, menu, action): the screen only ever loads granted rows, so after a revoke it
     * has no id for that checkbox and would otherwise INSERT a duplicate on the next grant - and a later
     * revoke would flip only one of two granted duplicates, leaving the permission on. The row is therefore
     * looked up by (role, menu, action) instead of trusting the id sent by the page, and every match is updated.
     */
    @PreAuthorize("@userAuthorizationService.isAccess('access','VIEW')")
    @PostMapping(value = "/access/{param}/save")
    public Response accessSave(@PathVariable String param) { // id = RoleID
        try {
            String[] arrOfStr = param.split(",");
            Long editedRoleId = Long.valueOf(arrOfStr[1]);
            Long formId = Long.valueOf(arrOfStr[2]);
            Long actionId = Long.valueOf(arrOfStr[3]);
            Boolean status = Boolean.valueOf(arrOfStr[4]);
            String url = this.menuService.findById(formId).getUrl();

            List<Access> existing = this.accessService.findByRoleIdAndFormIdAndActionId(editedRoleId, formId, actionId);
            Access access;
            String result;
            if (!existing.isEmpty()) {
                for (Access row : existing) {
                    row.setStatus(status);
                    row.setModifiedBy((Long) session.getAttribute("userId"));
                    row.setUrl(url);
                    this.accessService.save(row);
                }
                access = existing.get(0);
                result = "Update";
            } else {
                access = new Access();
                access.setRoleId(editedRoleId);
                access.setFormId(formId);
                access.setActionId(actionId);
                access.setStatus(status);
                access.setCreatedDate(new Timestamp(System.currentTimeMillis()));
                access.setCreatedBy((Long) session.getAttribute("userId"));
                access.setUrl(url);
                access = this.accessService.save(access);
                result = "Insert";
            }

            // Only refresh sidebar if editing own role's access
            Long currentRoleId = (Long) session.getAttribute("roleId");
            if (editedRoleId.equals(currentRoleId)) {
                session.setAttribute("HeadList",
                        this.menuService.findByParentList(currentRoleId));
                session.setAttribute("ChildList",
                        this.menuService.findByChildList(currentRoleId));
            }

            return new Response(result, access);

        } catch (Exception ex) {
            Response response = new Response("Error", errorMessage(ex));
            return response;
        }
    }
    //endregion
}
