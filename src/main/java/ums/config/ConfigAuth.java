package ums.config;

import ums.model.AuthRequestMap;
import ums.service.auth.AuthRequestMapService;
import ums.service.auth.AuthUserService;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.web.SecurityFilterChain;

import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;

import org.springframework.security.web.authentication.rememberme.JdbcTokenRepositoryImpl;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;


import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

import org.springframework.security.web.access.expression.WebExpressionAuthorizationManager;


import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.sql.DataSource;

import java.util.List;


@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class ConfigAuth {

    /*
     * ==========================================================
     * RESOURCE URLS
     * ==========================================================
     */

    private static final String[] PERMITALL_RESOURCE_LIST = {
            "/",
            "/index",
            "/registration",
            "/help",
            "/about",
            "/login",
            "/logout",
            "/getImage-**",
            "/webjars/**",
            "/css/**",
            "/fonts/**",
            "/js/**",
            "/images/**",
            "/font-awesome/**",
            "/gijgo/**",
            "/com/**",
            "/templates/**"
    };

    private static final String[] ADMIN_RESOURCE_LIST = {
            "/admin/**"
    };


    /*
     * ==========================================================
     * DATASOURCE
     * ==========================================================
     */

    public static DataSource dataSourceMM;


    /*
     * ==========================================================
     * SERVICES
     * ==========================================================
     */

    private final AuthUserService authUserService;

    private final AuthRequestMapService authRequestMapService;

    private final DataSource dataSource;

    private final AuthenticationSuccessHandler authenticationSuccessHandler;

    private final AuthenticationFailureHandler authenticationFailureHandler;

    private final LogoutSuccessHandler logoutSuccessHandler;


    /*
     * ==========================================================
     * CONSTRUCTOR
     * ==========================================================
     */

    public ConfigAuth(
            AuthUserService authUserService,
            AuthRequestMapService authRequestMapService,
            DataSource dataSource,
            AuthenticationSuccessHandler authenticationSuccessHandler,
            AuthenticationFailureHandler authenticationFailureHandler,
            LogoutSuccessHandler logoutSuccessHandler) {

        this.authUserService = authUserService;
        this.authRequestMapService = authRequestMapService;
        this.dataSource = dataSource;
        this.authenticationSuccessHandler = authenticationSuccessHandler;
        this.authenticationFailureHandler = authenticationFailureHandler;
        this.logoutSuccessHandler = logoutSuccessHandler;
    }


    /*
     * ==========================================================
     * PASSWORD ENCODER
     * ==========================================================
     */

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /*
     * Keep old method name compatibility if other classes
     * are calling bCryptPasswordEncoder()
     */

    @Bean
    public BCryptPasswordEncoder bCryptPasswordEncoder() {
        return new BCryptPasswordEncoder();
    }


    /*
     * ==========================================================
     * AUTHENTICATION PROVIDER
     * ==========================================================
     */

    @Bean
    public AuthenticationProvider authenticationProvider() {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(authUserService);

        provider.setPasswordEncoder(
                bCryptPasswordEncoder()
        );

        return provider;
    }


    /*
     * ==========================================================
     * SECURITY FILTER CHAIN
     * ==========================================================
     */

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        System.out.println("sec config loading");


        /*
         * ======================================================
         * AUTHORIZATION
         * ======================================================
         */

        http.authorizeHttpRequests(authorize -> {

            /*
             * Public resources
             */

            authorize
                    .requestMatchers(
                            PERMITALL_RESOURCE_LIST
                    )
                    .permitAll();


            /*
             * ADMIN
             */

            authorize
                    .requestMatchers(
                            ADMIN_RESOURCE_LIST
                    )
                    .hasAuthority("ROLE_ADMIN");


            /*
             * Dynamic authorization from AUTH_REQUEST_MAP
             */

            List<AuthRequestMap> requestMaps =
                    authRequestMapService.findAll();

            if (requestMaps != null) {

                for (AuthRequestMap requestMap : requestMaps) {

                    if (requestMap == null) {
                        continue;
                    }

                    String url =
                            requestMap.getUrl();

                    String config =
                            requestMap.getConfigAttribute();


                    if (url == null || url.isBlank()) {
                        continue;
                    }

                    if (config == null || config.isBlank()) {
                        continue;
                    }


                    /*
                     * "*" means public access
                     */

                    if ("*".equals(config)) {

                        authorize
                                .requestMatchers(url)
                                .permitAll();

                    } else {

                        /*
                         * Multiple roles
                         *
                         * Example:
                         *
                         * ADMIN,USER
                         */

                        if (config.contains(",")) {

                            String[] roles =
                                    config.split(",");

                            for (String role : roles) {

                                role = role.trim();

                                if (!role.isEmpty()) {

                                    authorize
                                            .requestMatchers(url)
                                            .access(
                                                    new WebExpressionAuthorizationManager(
                                                            "hasRole('" + role + "')"
                                                    )
                                            );
                                }
                            }

                        } else {

                            /*
                             * Single role
                             */

                            authorize
                                    .requestMatchers(url)
                                    .access(
                                            new WebExpressionAuthorizationManager(
                                                    "hasRole('" + config.trim() + "')"
                                            )
                                    );
                        }
                    }
                }
            }


            /*
             * Everything else requires authentication
             */

            authorize
                    .anyRequest()
                    .authenticated();
        });


        /*
         * ======================================================
         * HEADERS
         * ======================================================
         */

        http.headers(headers -> {

            /*
             * X-Frame-Options
             */

            headers.frameOptions(
                    frame -> frame.deny()
            );


            /*
             * HSTS
             *
             * NOTE:
             * This is normally useful when application is
             * running over HTTPS.
             */

            headers.httpStrictTransportSecurity(
                    hsts -> hsts
                            .maxAgeInSeconds(31536000)
                            .includeSubDomains(true)
            );


            /*
             * Referrer Policy
             */

            headers.referrerPolicy(
                    referrer -> referrer
                            .policy(
                                    ReferrerPolicyHeaderWriter.ReferrerPolicy
                                            .STRICT_ORIGIN_WHEN_CROSS_ORIGIN
                            )
            );


            /*
             * X-XSS-Protection
             *
             * Kept because the legacy application explicitly
             * configured this header.
             */

            headers.xssProtection(
                    xss -> xss
                            .headerValue(
                                    org.springframework.security.web.header.writers
                                            .XXssProtectionHeaderWriter
                                            .HeaderValue
                                            .ENABLED_MODE_BLOCK
                            )
            );


            /*
             * Custom security headers
             */

            headers.addHeaderWriter(
                    new StaticHeadersWriter(
                            "X-Content-Security-Policy",
                            "script-src 'self'"
                    )
            );


            /*
             * Content Security Policy
             *
             * Preserved from legacy configuration as closely
             * as possible.
             */

            headers.contentSecurityPolicy(
                    csp -> csp.policyDirectives(
                            "default-src 'self'; " +
                                    "style-src 'self' 'unsafe-inline' 'unsafe-eval'; " +
                                    "frame-ancestors 'none'; " +
                                    "script-src 'self' 'unsafe-inline'; " +
                                    "img-src 'self' data:; " +
                                    "font-src 'self' data:;"
                    )
            );
        });


        /*
         * ======================================================
         * CORS
         * ======================================================
         */

        http.cors(
                cors -> cors.configurationSource(
                        corsConfigurationSource()
                )
        );


        /*
         * ======================================================
         * CSRF
         * ======================================================
         *
         * Legacy code had CSRF enabled but did not configure
         * CookieCsrfTokenRepository.
         *
         * Therefore keep default CSRF behavior.
         */

        http.csrf(csrf -> {
            // Default Spring Security CSRF configuration
        });


        /*
         * ======================================================
         * FORM LOGIN
         * ======================================================
         */

        http.formLogin(form -> form

                .loginPage("/login")

                .permitAll()

                .successHandler(
                        authenticationSuccessHandler
                )

                .failureHandler(
                        authenticationFailureHandler
                )

                .usernameParameter("username")

                .passwordParameter("password")
        );


        /*
         * ======================================================
         * LOGOUT
         * ======================================================
         */

        http.logout(logout -> logout

                .logoutUrl("/logout")

                .logoutSuccessHandler(
                        logoutSuccessHandler
                )

                .logoutSuccessUrl("/login")

                .deleteCookies(
                        "JSESSIONID",
                        "remember-me"
                )

                .clearAuthentication(true)

                .invalidateHttpSession(true)

                .permitAll()
        );


        /*
         * ======================================================
         * EXCEPTION HANDLING
         * ======================================================
         */

        http.exceptionHandling(exception -> exception

                .accessDeniedPage("/access-denied")
        );


        /*
         * ======================================================
         * CUSTOM FILTERS
         * ======================================================
         */

        http.addFilterAfter(
                new SameSiteFilter(),
                BasicAuthenticationFilter.class
        );

        http.addFilterAfter(
                new HSTSFilter(),
                BasicAuthenticationFilter.class
        );


        /*
         * ======================================================
         * SESSION MANAGEMENT
         * ======================================================
         */

        http.sessionManagement(session -> session

                .invalidSessionUrl(
                        "/compatibilityError"
                )

                .maximumSessions(60)

                .expiredUrl(
                        "/login?logout=true"
                )
        );


        /*
         * ======================================================
         * REMEMBER ME
         * ======================================================
         *
         * Existing value: 60 seconds
         *
         * Keeping the existing value intentionally.
         */

        http.rememberMe(remember -> remember

                .rememberMeParameter("remember-me")

                .tokenRepository(
                        persistentTokenRepository()
                )

                .tokenValiditySeconds(60)

                .userDetailsService(
                        authUserService
                )
        );


        /*
         * ======================================================
         * BUILD
         * ======================================================
         */

        return http.build();
    }


    /*
     * ==========================================================
     * PERSISTENT REMEMBER-ME TOKEN REPOSITORY
     * ==========================================================
     */

    @Bean
    public PersistentTokenRepository persistentTokenRepository() {

        JdbcTokenRepositoryImpl tokenRepository =
                new JdbcTokenRepositoryImpl();

        tokenRepository.setDataSource(
                dataSource
        );

        /*
         * Keep compatibility with existing code:
         *
         * ConfigAuth.dataSourceMM
         */

        dataSourceMM = dataSource;

        return tokenRepository;
    }


    /*
     * ==========================================================
     * AUTHENTICATION TRUST RESOLVER
     * ==========================================================
     */

    @Bean
    public AuthenticationTrustResolver
    getAuthenticationTrustResolver() {

        return new AuthenticationTrustResolverImpl();
    }


    /*
     * ==========================================================
     * CORS CONFIGURATION
     * ==========================================================
     */

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration =
                new CorsConfiguration();

        /*
         * Equivalent to:
         *
         * new CorsConfiguration().applyPermitDefaultValues()
         */

        configuration.applyPermitDefaultValues();


        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration(
                "/**",
                configuration
        );

        return source;
    }
}