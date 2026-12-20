package com.tychewealth.testconfig;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tychewealth.auth.mapper.AuthMapper;
import org.mapstruct.factory.Mappers;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

/** Shared MVC configuration for BFF integration-test application contexts. */
@TestConfiguration(proxyBeanMethods = false)
@EnableWebMvc
public class BffMvcTestConfiguration {
  @Bean
  ObjectMapper objectMapper() {
    return new ObjectMapper();
  }

  @Bean
  AuthMapper authMapper() {
    return Mappers.getMapper(AuthMapper.class);
  }
}
