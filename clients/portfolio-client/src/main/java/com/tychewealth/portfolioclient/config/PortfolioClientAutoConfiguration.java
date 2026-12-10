package com.tychewealth.portfolioclient.config;

import com.tychewealth.portfolioclient.PortfolioClient;
import java.net.http.HttpClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.web.client.RestClientAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Registers portfolio-client configuration when its base URL is provided. */
@AutoConfiguration(after = RestClientAutoConfiguration.class)
@ConditionalOnClass(RestClient.class)
@ConditionalOnProperty(prefix = "clients.portfolio-service", name = "base-url")
@EnableConfigurationProperties(PortfolioClientProperties.class)
public class PortfolioClientAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  PortfolioClient portfolioClient(
      RestClient.Builder restClientBuilder, PortfolioClientProperties properties) {
    HttpClient httpClient =
        HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(properties.readTimeout());

    RestClient restClient =
        restClientBuilder.baseUrl(properties.baseUrl()).requestFactory(requestFactory).build();
    return new PortfolioClient(restClient);
  }
}
