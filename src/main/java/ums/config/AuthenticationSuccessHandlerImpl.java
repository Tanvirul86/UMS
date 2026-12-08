package ums.config;

import ums.model.auth.AuthRole;
import ums.model.auth.AuthUser;
import ums.repo.auth.AuthUserRepository;
import org.apache.catalina.session.StandardSession;
import org.springframework.security.core.context.SecurityContextHolder;
import ums.service.auth.AuthUserExt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.WebAttributes;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.LocaleResolver;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.Time;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;


@Component
public class AuthenticationSuccessHandlerImpl implements AuthenticationSuccessHandler {

    private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

    @Autowired
    private AuthUserRepository authUserRepository;

    @Autowired
    private LocaleResolver localeResolver;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest httpServletRequest,
                                        HttpServletResponse httpServletResponse,
                                        Authentication authentication) throws IOException, ServletException {

//        String contextPath = httpServletRequest.getContextPath();
        httpServletRequest.getSession().setAttribute("contextPath",httpServletRequest.getContextPath());

        final Locale current = localeResolver.resolveLocale(httpServletRequest);

        AuthUserExt authUserExt = (AuthUserExt) authentication.getPrincipal();
        httpServletRequest.getSession().setAttribute("userId",authUserExt.getAuthUser().getId());

        // a correct password clears the wrong ones counted so far
        authUserRepository.clearFailedAttempts(authUserExt.getAuthUser().getId());

        Long roleId=0L;
        for (AuthRole rol:authUserExt.getAuthUser().getAuthRoles()) {
            httpServletRequest.getSession().setAttribute("roleId",rol.getId());
            roleId = rol.getId();
            break;
        }

        if(authUserExt.getAuthUser().getSignature()==null && (authUserExt.getAuthUser().getId()!=1L && roleId != 2L)){
            redirectStrategy.sendRedirect(httpServletRequest, httpServletResponse, "/redirect");
        }
        else{
            redirectStrategy.sendRedirect(httpServletRequest, httpServletResponse, "/main");
        }
    }
}
