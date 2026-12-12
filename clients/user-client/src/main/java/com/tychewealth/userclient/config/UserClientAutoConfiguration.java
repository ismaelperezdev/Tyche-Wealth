package com.tychewealth.userclient.config;

import com.tychewealth.userclient.UserClient;
import java.net.http.HttpClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.web.client.RestClientAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Registers user-client configuration when its base URL is provided. */
@AutoConfiguration(after = RestClientAutoConfiguration.class)
@ConditionalOnClass(RestClient.class)
@ConditionalOnProperty(prefix = "clients.user-service", name = "base-url")
@EnableConfigurationProperties(UserClientProperties.class)
public class UserClientAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  UserClient userClient(
      RestClient.Builder restClientBuilder,
      UserClientProperties properties,
      ObjectProvider<UserClientRestClientCustomizer> customizers) {
    HttpClient httpClient =
        HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(properties.readTimeout());

    restClientBuilder.baseUrl(properties.baseUrl()).requestFactory(requestFactory);
    customizers.orderedStream().forEach(customizer -> customizer.customize(restClientBuilder));
    RestClient restClient = restClientBuilder.build();
    return new UserClient(restClient);
  }
}
