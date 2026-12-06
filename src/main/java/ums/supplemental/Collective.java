package ums.supplemental;

import ums.model.auth.AuthRole;
import org.springframework.data.domain.Page;
import ums.model.Message;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.ui.Model;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Set;


public class Collective {

    public void Message(String msg, boolean isSuccess, Model model){
        Message message = new Message();
        message.setDisplay(msg != "");
        message.setSuccess(isSuccess);
        message.setMessage(msg);
        model.addAttribute("msg",message);
    }


    public String errorMessage(Exception ex){
        Throwable root = ex;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage();
        return (message == null || message.isBlank()) ? "Unable to complete the request." : message;
    }


    //region For Pageable Blogger
        //region Paging Calculation

//        public static final int pageContentSize = 25;
        public static int pageContentSize = 25;
        public Model Paging(Model model, Page<?> page, int currentPage, String pagingURL){

            int totalPages = page.getTotalPages();
            long totalItems = page.getTotalElements();
//                List<?> list = page.getContent();

            //region Starting Point decided
            int tempCurrentPage=(currentPage-3);
            int start = 0;
            if (tempCurrentPage <= 1){
                start=1;
            }else if (tempCurrentPage>totalPages && totalPages<5){
                start=1;
            }else if (tempCurrentPage>totalPages){
                start=totalPages;
            }else{
                start=tempCurrentPage;
            }
            //endregion

            int end = ((start+4) <= totalPages) ? (start+4) : totalPages ;
            int diffrence = Difference(start, end);
            if (diffrence<5 && totalPages>=5 ){
                start += (diffrence-5) > 5 ? 0 : (diffrence-5);
            }

            //region Current Page Selection
            if (currentPage<1){
                currentPage=1;
            }else if (currentPage>totalPages){
                currentPage=totalPages;
            }
            //endregion



            model.addAttribute("start",start);
            model.addAttribute("end",end);
            model.addAttribute("currentPage",currentPage);
            model.addAttribute("totalPages",totalPages);
            model.addAttribute("totalItems",totalItems);
            model.addAttribute("pagingURL",pagingURL);
            model.addAttribute("serial",pageContentSize*(currentPage-1));



            return model;
        }

    public Pageable Pageable(int pageNumber) {
        return PageRequest.of(
                Math.abs(pageNumber) < 1 ? 0 : Math.abs(pageNumber) - 1,
                Collective.pageContentSize
        );
    }
        //endregion
    //endregion


    public AuthRole getUserRole(Set<AuthRole> authRoles){
        AuthRole authRole =new AuthRole();
        for (AuthRole rol:authRoles) {
            authRole=rol;
            break;
        }
        return authRole;
    }

    private int Difference(int start, int end){
        int count=0;
        for(int i=start; i<=end; i++){
            count++;
        }
        return count;
    }

}
