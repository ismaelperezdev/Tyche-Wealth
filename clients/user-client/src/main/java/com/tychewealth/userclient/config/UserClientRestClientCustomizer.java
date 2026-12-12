package com.tychewealth.userclient.config;

import com.tychewealth.userclient.UserClient;
import org.springframework.web.client.RestClient;

/** Customizes the {@link RestClient} used only by the auto-configured {@link UserClient}. */
@FunctionalInterface
public interface UserClientRestClientCustomizer {

  void customize(RestClient.Builder restClientBuilder);
}
