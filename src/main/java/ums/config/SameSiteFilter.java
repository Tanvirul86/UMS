package ums.config;


import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.GenericFilterBean;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLConnection;
import java.util.Collection;
import org.apache.commons.lang.StringUtils;
import org.springframework.web.util.WebUtils;

@Component
public class SameSiteFilter extends GenericFilterBean {
//    private Logger LOG = LoggerFactory.getLogger(SameSiteFilter.class);
    final String sameSiteAttribute = "; SameSite=strict";
    final String secureAttribute = "; Secure";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
//    public void doFilter(HttpServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
//        HttpServletResponse resp = (HttpServletResponse)response;
        response = addSameSiteCookieAttribute((HttpServletResponse) response);

//        HttpServletRequest req = (HttpServletRequest) request;
//        System.out.println(getCookieValue(req,"JSESSIONID"));



        chain.doFilter(request, response);

        addSameSiteAttribute((HttpServletResponse) response); // add SameSite=strict cookie attribute
    }

    private HttpServletResponse addSameSiteCookieAttribute(HttpServletResponse response) {
        Collection<String> header = response.getHeaders(HttpHeaders.SET_COOKIE);

//        LOG.info(String.format("%s; %s", header, "SameSite=None; Secure"));
        response.setHeader(HttpHeaders.SET_COOKIE, String.format("%s; %s", header, "SameSite=strict; Secure; HttpOnly"));
        return response;
    }


    //////////////////////



    public static String getCookieValue(HttpServletRequest request, String name) throws IOException {
//    public static String getCookieValue(HttpServletRequest request, HttpServletResponse response, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (name.equals(cookie.getName())) {
                    String cook = cookie.getName();
//                    URLConnection connection = new URL("http://localhost:8080/ums").openConnection();
//                    System.out.println(connection.getHeaderFields());

                    return cookie.getName();
                }
            }
        }
        return null;
    }

    private void addSameSiteAttribute(HttpServletResponse response) {
        Collection<String> headers = response.getHeaders(HttpHeaders.SET_COOKIE);
        boolean firstHeader = true;
        for (String header : headers) {
            if (firstHeader) {
                response.setHeader(HttpHeaders.SET_COOKIE, String.format("%s; %s", header, "SameSite=Strict"));
                firstHeader = false;
                continue;
            }
            response.addHeader("Set-Cookie", String.format("%s; %s", header, "SameSite=Strict"));
        }
    }

}
