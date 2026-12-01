package com.tychewealth.email;

import static com.tychewealth.constants.ApiConstants.RESEND_EMAILS_PATH;
import static com.tychewealth.constants.AuthConstants.AUTHORIZATION_HEADER;
import static com.tychewealth.constants.AuthConstants.TOKEN_TYPE_BEARER_PREFIX;
import static com.tychewealth.constants.TestConstants.TEST_EMAIL_HTML_BODY;
import static com.tychewealth.constants.TestConstants.TEST_EMAIL_SUBJECT_VERIFY;
import static com.tychewealth.constants.TestConstants.TEST_EMAIL_VALID;
import static com.tychewealth.constants.TestConstants.TEST_RESEND_BASE_URL;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import com.tychewealth.dto.email.ResendEmailPropertiesDto;
import com.tychewealth.dto.email.request.EmailMessageDto;
import com.tychewealth.enums.EmailSendResult;
import com.tychewealth.error.exception.EmailException;
import com.tychewealth.testhelper.InMemoryRateLimitStore;
import com.tychewealth.testhelper.RateLimitWebTestHelper.MutableClock;
import com.tychewealth.utils.FixtureLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class EmailSenderTest {

  private static final String SEND_EMAIL_REQUEST_FIXTURE =
      "/fixtures/email/send-email-request.json";
  private static final String NULL_JSON = "{}";
  private static final String TEST_EMAIL_TEXT_BODY = "Hello";
  private static final int TEST_EMAIL_DAILY_LIMIT = 2;
  private static final String TEST_RESEND_API_KEY = "re_test_key";
  private static final String TEST_RESEND_FROM = "Tyche Wealth <auth@tyche-wealth.com>";

  private MockRestServiceServer mockRestServiceServer;
  private EmailSender emailSender;

  @BeforeEach
  void setUp() {
    RestClient.Builder restClientBuilder = RestClient.builder();
    mockRestServiceServer = MockRestServiceServer.bindTo(restClientBuilder).build();

    ResendEmailPropertiesDto resendEmailProperties = new ResendEmailPropertiesDto();
    resendEmailProperties.setApiKey(TEST_RESEND_API_KEY);
    resendEmailProperties.setFrom(TEST_RESEND_FROM);
    resendEmailProperties.setBaseUrl(TEST_RESEND_BASE_URL);
    MutableClock clock = new MutableClock();

    RestClient restClient = restClientBuilder.baseUrl(TEST_RESEND_BASE_URL).build();
    emailSender =
        new EmailSender(
            restClient,
            resendEmailProperties,
            TEST_EMAIL_DAILY_LIMIT,
            new InMemoryRateLimitStore(clock),
            clock);
  }

  @Test
  void sendPostsEmailToResend() throws IOException {
    mockRestServiceServer
        .expect(requestTo(TEST_RESEND_BASE_URL + RESEND_EMAILS_PATH))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header(AUTHORIZATION_HEADER, TOKEN_TYPE_BEARER_PREFIX + TEST_RESEND_API_KEY))
        .andExpect(content().contentType(MediaType.APPLICATION_JSON))
        .andExpect(content().json(FixtureLoader.readString(SEND_EMAIL_REQUEST_FIXTURE)))
        .andExpect(jsonPath("$.attachments[0].filename").value("tyche-wealth-logo.png"))
        .andExpect(jsonPath("$.attachments[0].content_id").value("tyche-wealth-logo"))
        .andExpect(
            jsonPath("$.attachments[0].content")
                .value(Base64.getEncoder().encodeToString(readLogoBytes())))
        .andRespond(
            withStatus(HttpStatus.OK).contentType(MediaType.APPLICATION_JSON).body(NULL_JSON));

    assertSame(
        EmailSendResult.DELIVERED,
        emailSender.send(
            new EmailMessageDto(
                TEST_EMAIL_VALID,
                TEST_EMAIL_SUBJECT_VERIFY,
                TEST_EMAIL_HTML_BODY,
                TEST_EMAIL_TEXT_BODY)));

    mockRestServiceServer.verify();
  }

  @Test
  void authEmailTemplatesReferenceInlineLogoAndKeepAccessibleBrandName() throws IOException {
    for (String templateName :
        new String[] {
          "templates/email/verify-email.html",
          "templates/email/verify-login-device.html",
          "templates/email/forgot_password.html"
        }) {
      String template = new String(readClasspathResource(templateName), StandardCharsets.UTF_8);
      assertTrue(template.contains("src=\"cid:tyche-wealth-logo\""), templateName);
      assertTrue(template.contains("alt=\"Tyche Wealth\""), templateName);
      assertTrue(template.contains(">Tyche Wealth</span>"), templateName);
    }
  }

  private byte[] readLogoBytes() throws IOException {
    return readClasspathResource("templates/email/assets/tyche-wealth-logo.png");
  }

  private byte[] readClasspathResource(String resourceName) throws IOException {
    try (var inputStream = new ClassPathResource(resourceName).getInputStream()) {
      return inputStream.readAllBytes();
    }
  }

  @Test
  void sendWrapsProviderFailures() {
    mockRestServiceServer
        .expect(requestTo(TEST_RESEND_BASE_URL + RESEND_EMAILS_PATH))
        .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
    EmailMessageDto emailMessageDto =
        new EmailMessageDto(
            TEST_EMAIL_VALID, TEST_EMAIL_SUBJECT_VERIFY, TEST_EMAIL_HTML_BODY, null);

    assertThrows(EmailException.class, () -> emailSender.send(emailMessageDto));
  }

  @Test
  void sendFailsWhenDailyQuotaIsExceeded() {
    mockRestServiceServer
        .expect(requestTo(TEST_RESEND_BASE_URL + RESEND_EMAILS_PATH))
        .andRespond(
            withStatus(HttpStatus.OK).contentType(MediaType.APPLICATION_JSON).body(NULL_JSON));
    mockRestServiceServer
        .expect(requestTo(TEST_RESEND_BASE_URL + RESEND_EMAILS_PATH))
        .andRespond(
            withStatus(HttpStatus.OK).contentType(MediaType.APPLICATION_JSON).body(NULL_JSON));

    assertSame(
        EmailSendResult.DELIVERED,
        emailSender.send(
            new EmailMessageDto(
                TEST_EMAIL_VALID, TEST_EMAIL_SUBJECT_VERIFY, TEST_EMAIL_HTML_BODY, null)));
    assertSame(
        EmailSendResult.DELIVERED,
        emailSender.send(
            new EmailMessageDto(
                TEST_EMAIL_VALID, TEST_EMAIL_SUBJECT_VERIFY, TEST_EMAIL_HTML_BODY, null)));
    assertSame(
        EmailSendResult.SKIPPED_DAILY_QUOTA,
        emailSender.send(
            new EmailMessageDto(
                TEST_EMAIL_VALID, TEST_EMAIL_SUBJECT_VERIFY, TEST_EMAIL_HTML_BODY, null)));

    mockRestServiceServer.verify();
  }
}
