package ums.config;

import ums.model.auth.AuthUser;
import ums.model.CustomTime;
import ums.service.auth.AuthUserService;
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
import java.sql.Time;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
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
        if(user!=null){
            if(user.getFailedAttempt()>3){
                Date date=new Date();
                SimpleDateFormat timeFormat=new SimpleDateFormat("hh:mm:ss");
//            System.out.println(CustomTime.difference(user.getFailedAttemptTime(), Time.valueOf(timeFormat.format(date))));
                int time = Integer.parseInt(CustomTime.difference(user.getFailedAttemptTime(), Time.valueOf(timeFormat.format(date))).toString().split(":")[1]);
                if (time>45){
                    user.setFailedAttempt(0);
                    user.setAccountLocked(false);

                    Calendar now = Calendar.getInstance();
                    now.set(Calendar.HOUR, 0);
                    now.set(Calendar.MINUTE, 0);
                    now.set(Calendar.SECOND, 0);
                    now.set(Calendar.HOUR_OF_DAY, 0);
                    user.setFailedAttemptTime(Time.valueOf(timeFormat.format(now.getTime())));
                    this.authUserService.save(user);
                }
//                errorMessage = messageSource.getMessage("auth.badCredentials.label", null, locale);
//                response.setStatus(400);
            }
            else if (user != null) {
                Date date=new Date();
                SimpleDateFormat timeFormat=new SimpleDateFormat("hh:mm:ss");
                user.setFailedAttemptTime(Time.valueOf(timeFormat.format(date)));
                user.setFailedAttempt(user.getFailedAttempt()+1);
                if (user.getFailedAttempt()>3){
                    user.setAccountLocked(true);
                }
                this.authUserService.save(user);
            }
        }

        //endregion


          request.getSession().setAttribute(WebAttributes.AUTHENTICATION_EXCEPTION, errorMessage);

    }
}
