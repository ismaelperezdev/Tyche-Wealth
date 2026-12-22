package com.tychewealth.testconfig;

import com.tychewealth.auth.mapper.AuthMapper;
import org.mapstruct.factory.Mappers;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Shared MVC configuration for BFF integration-test application contexts. */
@TestConfiguration(proxyBeanMethods = false)
@EnableAutoConfiguration
public class BffMvcTestConfiguration {
  @Bean
  AuthMapper authMapper() {
    return Mappers.getMapper(AuthMapper.class);
  }
}
