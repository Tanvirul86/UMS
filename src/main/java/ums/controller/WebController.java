package ums.controller;

import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Controller
public class WebController implements ErrorController {

    @RequestMapping("/error")
    public String defaultErrorMessage(
            Model model,
            HttpServletResponse response,
            HttpServletRequest request) {

        model.addAttribute("StatusCode", response.getStatus());
        model.addAttribute("StatusMessage", response.getHeaderNames());

        model.addAttribute(
                "BasePath",
                request.getScheme()
                        + "://"
                        + request.getServerName()
                        + ":"
                        + request.getServerPort()
                        + request.getContextPath()
                        + "/main"
        );

        response.setHeader(
                "Access-Control-Allow-Origin",
                "Origin"
        );

        response.setHeader(
                "Access-Control-Allow-Credentials",
                "false"
        );

        response.setHeader(
                "Access-Control-Allow-Methods",
                "POST, GET, PUT, OPTIONS, DELETE"
        );

        response.setHeader(
                "Access-Control-Max-Age",
                "3600"
        );

        response.setHeader(
                "Access-Control-Allow-Headers",
                "X-Requested-With, Content-Type, Authorization, Origin, Accept, Access-Control-Request-Method, Access-Control-Request-Headers"
        );

        response.setHeader(
                "X-XSS-Protection",
                "1; mode=block"
        );

        response.setHeader(
                "Content-Security-Policy",
                "default-src 'self'; " +
                        "style-src 'self' 'unsafe-inline'; " +
                        "script-src 'self' 'unsafe-inline'; " +
                        "img-src 'self' data:; " +
                        "font-src 'self' data:; " +
                        "frame-ancestors 'none';"
        );

        response.setHeader(
                "Referrer-Policy",
                "strict-origin-when-cross-origin"
        );

        response.setHeader(
                "X-Content-Type-Options",
                "nosniff"
        );

        response.setHeader(
                "X-Frame-Options",
                "DENY"
        );

        response.setHeader(
                "Cache-Control",
                "no-store"
        );

        return "error";
    }
}