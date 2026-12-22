package com.tychewealth.shared.config;

import com.tychewealth.auth.controller.AuthApiConstants;
import com.tychewealth.shared.error.handler.ErrorDefinition;
import com.tychewealth.shared.error.handler.ErrorHandler;
import com.tychewealth.shared.security.controller.CsrfTokenController;
import com.tychewealth.shared.session.BffAbsoluteSessionExpirationFilter;
import com.tychewealth.shared.session.BffSessionCookieHelper;
import com.tychewealth.shared.session.BffSessionHelper;
import com.tychewealth.shared.session.BffSessionLifetime;
import com.tychewealth.shared.session.SessionCapacityExceptionFilter;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

/** Provides the browser-facing security foundation for the BFF. */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class BffSecurityConfiguration {

  @Bean
  BffSessionCookieHelper bffSessionCookieHelper(
      @Value("${server.servlet.session.cookie.secure:true}") boolean secureSessionCookie) {
    return new BffSessionCookieHelper(secureSessionCookie);
  }

  @Bean
  BffSessionHelper bffSessionHelper() {
    return new BffSessionHelper();
  }

  @Bean
  BffSessionLifetime bffSessionLifetime(
      @Value("${app.session.absolute-timeout:8h}") Duration absoluteTimeout) {
    return new BffSessionLifetime(absoluteTimeout, Clock.systemUTC());
  }

  @Bean
  WebServerFactoryCustomizer<TomcatServletWebServerFactory> tomcatSessionCapacityCustomizer(
      @Value("${app.session.max-sessions:1000}") int maximumSessions) {
    if (maximumSessions < 1) {
      throw new IllegalArgumentException("The maximum session count must be positive");
    }
    return factory ->
        factory.addContextCustomizers(
            context -> {
              org.apache.catalina.session.StandardManager manager =
                  new org.apache.catalina.session.StandardManager();
              manager.setMaxActiveSessions(maximumSessions);
              context.setManager(manager);
            });
  }

  @Bean
  FilterRegistrationBean<SessionCapacityExceptionFilter> sessionCapacityExceptionFilter(
      ErrorHandler errorHandler) {
    FilterRegistrationBean<SessionCapacityExceptionFilter> registration =
        new FilterRegistrationBean<>();
    registration.setFilter(new SessionCapacityExceptionFilter(errorHandler));
    registration.setOrder(Integer.MIN_VALUE);
    return registration;
  }

  @Bean
  SecurityFilterChain bffSecurityFilterChain(
      HttpSecurity http, ErrorHandler errorHandler, BffSessionLifetime sessionLifetime)
      throws Exception {
    return http.formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .csrf(csrf -> csrf.csrfTokenRepository(new HttpSessionCsrfTokenRepository()))
        .sessionManagement(
            session -> session.sessionFixation(fixation -> fixation.changeSessionId()))
        .authorizeHttpRequests(
            authorize ->
                authorize
                    .requestMatchers(HttpMethod.GET, CsrfTokenController.PATH)
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, AuthApiConstants.LOGIN_PATH)
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, AuthApiConstants.REGISTER_PATH)
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, AuthApiConstants.VERIFY_REGISTRATION_PATH)
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, AuthApiConstants.VERIFY_LOGIN_DEVICE_PATH)
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, AuthApiConstants.FORGOT_PASSWORD_PATH)
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, AuthApiConstants.RESET_PASSWORD_PATH)
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, AuthApiConstants.RESEND_VERIFICATION_PATH)
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .exceptionHandling(
            errors ->
                errors
                    .authenticationEntryPoint(
                        (request, response, exception) ->
                            errorHandler.handle(response, ErrorDefinition.UNAUTHORIZED))
                    .accessDeniedHandler(
                        (request, response, exception) ->
                            errorHandler.handle(response, ErrorDefinition.FORBIDDEN)))
        .addFilterAfter(
            new BffAbsoluteSessionExpirationFilter(sessionLifetime, errorHandler),
            org.springframework.security.web.context.SecurityContextHolderFilter.class)
        .build();
  }
}
