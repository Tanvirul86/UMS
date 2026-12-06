package ums.config;

import org.springframework.http.HttpHeaders;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collection;

public class HSTSFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {

    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {
        HttpServletResponse httpResponse = (HttpServletResponse) servletResponse;
        HttpServletRequest request = (HttpServletRequest) servletRequest; //Add
//        httpResponse.addHeader("Access-Control-Allow-Origin", request.getHeader("Origin"));
        httpResponse.addHeader("Access-Control-Allow-Origin", "Origin");

        httpResponse.setHeader("Access-Control-Allow-Credentials", "false");//Add
        httpResponse.setHeader("Access-Control-Allow-Methods", "POST, GET, PUT, OPTIONS, DELETE");//Add
        httpResponse.setHeader("Access-Control-Max-Age", "3600");//Add
        httpResponse.setHeader("Access-Control-Allow-Headers", "X-Requested-With, Content-Type, Authorization, Origin, Accept, Access-Control-Request-Method, Access-Control-Request-Headers");//Add

        //region Newly add Header
        httpResponse.addHeader("X-XSS-Protection", "0");
        httpResponse.addHeader("frame-ancestors", "none");
        httpResponse.addHeader("strict-transport-security", "max-age=31536000; includeSubDomains");
        httpResponse.addHeader("X-Content-Type-Options", "nosniff");
        httpResponse.addHeader("Referrer-Policy", "unsafe-url");
        httpResponse.addHeader("X-Frame-Options", "deny");
        httpResponse.addHeader("X-permitted-cross-domain-policies", "master-only");
//        httpResponse.addHeader("Content-Security-Policy", "'script-src' 'self' 'unsafe-inline'");


        //endregion

        Collection<String> header = httpResponse.getHeaders(HttpHeaders.SET_COOKIE);//Add
        httpResponse.setHeader(HttpHeaders.SET_COOKIE, String.format("%s; %s", header, "SameSite=strict; Secure; HttpOnly"));//Add

        filterChain.doFilter(servletRequest, servletResponse);

    }

    @Override
    public void destroy() {

    }
}