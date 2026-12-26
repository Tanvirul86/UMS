package ums.config;

import ums.auth.model.AuthUser;
import ums.auth.service.AuthUserService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.WebAttributes;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.LocaleResolver;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Locale;


@Component
public class AuthenticationFailureHandlerImpl extends SimpleUrlAuthenticationFailureHandler {

    private static final String NOT_YET_USER_VERIFIED_ERROR_KEY = "user.not.verified.message";
    private static final String USERNAME = "username";
    private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

    @Autowired
    private AuthUserService authUserService;

    @Autowired
    private MessageSource messageSource;

    @Autowired
    private LocaleResolver localeResolver;

    @Override
    public void onAuthenticationFailure(final HttpServletRequest request,
                                        final HttpServletResponse response,
                                        final AuthenticationException exception)
            throws IOException, ServletException {
        setDefaultFailureUrl("/login?error=true");

        String UserName = request.getParameter(USERNAME);

        AuthUser user = authUserService.findByUsername(UserName);

        if (UserName==null)
            setDefaultFailureUrl("/login");
        try {
//            AuthUser authUser = authUserService.findByUsername(request.getParameter(USERNAME));
            if (user != null) {
                System.out.println("fail user found: " + user);
            }
        } catch (Exception exc) {

        }

        super.onAuthenticationFailure(request, response, exception);

        Locale locale = localeResolver.resolveLocale(request);

        if ((locale + "").equals("en_US"))
            locale = new Locale("", "");

        String errorMessage;
        if (exception instanceof BadCredentialsException)
            errorMessage = messageSource.getMessage("auth.badCredentials.label", null, locale);
        else
            errorMessage = messageSource.getMessage(exception.getMessage(), null, locale);

        if (UserName==null)
//            errorMessage = null;
            errorMessage = "Please Input Correct User Name & Password.";

        //region Lock Account
        // 4 wrong passwords lock the account; AuthUserServiceImpl lifts the lock after 45 minutes.
        // Attempts on an account that is already locked do not extend it.
        if (user != null && exception instanceof BadCredentialsException && !user.getAccountLocked()) {
            user.setFailedAttempt(user.getFailedAttempt() + 1);
            user.setLastFailedAt(LocalDateTime.now());
            if (user.getFailedAttempt() > 3) {
                user.setAccountLocked(true);
            }
            this.authUserService.save(user);
        }

        //endregion


          request.getSession().setAttribute(WebAttributes.AUTHENTICATION_EXCEPTION, errorMessage);

    }
}
