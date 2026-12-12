package com.tychewealth.shared.config;

import com.tychewealth.userclient.config.UserClientRestClientCustomizer;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Adds trusted client-IP metadata only to requests sent through the BFF's UserClient. */
@Configuration(proxyBeanMethods = false)
public class BffUserClientConfiguration {
  private static final String CLIENT_IP_HEADER = "X-Tyche-Client-IP";
  private static final String INTERNAL_SECRET_HEADER = "X-Tyche-Internal-Secret";

  @Bean
  UserClientRestClientCustomizer bffUserClientRestClientCustomizer(
      @Value("${app.security.bff-ip-forwarding.shared-secret:}") String sharedSecret) {
    return restClientBuilder ->
        restClientBuilder.requestInterceptor(
            (request, body, execution) -> {
              request.getHeaders().remove(CLIENT_IP_HEADER);
              request.getHeaders().remove(INTERNAL_SECRET_HEADER);

              HttpServletRequest incomingRequest = currentServletRequest();
              if (StringUtils.hasText(sharedSecret) && incomingRequest != null) {
                String clientIp = incomingRequest.getRemoteAddr();
                if (StringUtils.hasText(clientIp)) {
                  request.getHeaders().set(CLIENT_IP_HEADER, clientIp);
                  request.getHeaders().set(INTERNAL_SECRET_HEADER, sharedSecret);
                }
              }

              return execution.execute(request, body);
            });
  }

  private static HttpServletRequest currentServletRequest() {
    RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
    if (requestAttributes instanceof ServletRequestAttributes servletRequestAttributes) {
      return servletRequestAttributes.getRequest();
    }
    return null;
  }
}
