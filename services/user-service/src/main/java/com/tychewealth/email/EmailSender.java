package com.tychewealth.email;

import static com.tychewealth.constants.ApiConstants.RESEND_EMAILS_PATH;
import static com.tychewealth.constants.AuthConstants.AUTHORIZATION_HEADER;
import static com.tychewealth.constants.AuthConstants.TOKEN_TYPE_BEARER_PREFIX;
import static com.tychewealth.constants.LogConstants.EMAIL;
import static com.tychewealth.constants.LogConstants.EMAIL_DAILY_QUOTA_SKIPPED_MESSAGE;
import static com.tychewealth.constants.LogConstants.REQUEST_CONFLICT;
import static com.tychewealth.constants.LogConstants.RESEND_DELIVERY_FAILED_MESSAGE;
import static com.tychewealth.constants.LogConstants.SEND_ACTION;
import static com.tychewealth.constants.RedisConstants.EMAIL_DAILY_LIMIT_CLIENT_KEY;
import static com.tychewealth.constants.RedisConstants.EMAIL_DAILY_LIMIT_NAMESPACE;
import static com.tychewealth.utils.Utils.currentUtcDate;
import static com.tychewealth.utils.Utils.durationUntilNextUtcMidnight;

import com.tychewealth.dto.email.ResendEmailPropertiesDto;
import com.tychewealth.dto.email.request.EmailMessageDto;
import com.tychewealth.dto.email.request.ResendSendEmailRequestDto;
import com.tychewealth.enums.EmailSendResult;
import com.tychewealth.error.exception.EmailException;
import com.tychewealth.error.handler.ErrorDefinition;
import com.tychewealth.ratelimit.RateLimitStore;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Sends transactional emails through the configured Resend API client.
 *
 * <p>Applies the service-wide daily delivery quota through {@link RateLimitStore}, maps the
 * internal {@link EmailMessageDto} contract to Resend's request format, and translates delivery
 * outcomes into {@link EmailSendResult} values. Transport failures are logged and exposed to the
 * application as an {@link EmailException} so callers do not depend on the underlying HTTP client.
 */
@Slf4j
@RequiredArgsConstructor
public class EmailSender {

  private final RestClient restClient;
  private final ResendEmailPropertiesDto resendEmailProperties;
  private final int emailDailyLimit;
  private final RateLimitStore rateLimitStore;
  private final Clock clock;

  public EmailSendResult send(EmailMessageDto emailMessageDto) {
    if (!canSendWithinDailyQuota()) {
      return EmailSendResult.SKIPPED_DAILY_QUOTA;
    }

    try {
      restClient
          .post()
          .uri(RESEND_EMAILS_PATH)
          .contentType(MediaType.APPLICATION_JSON)
          .header(
              AUTHORIZATION_HEADER, TOKEN_TYPE_BEARER_PREFIX + resendEmailProperties.getApiKey())
          .body(toResendRequest(emailMessageDto))
          .retrieve()
          .toBodilessEntity();
      return EmailSendResult.DELIVERED;
    } catch (RestClientException ex) {
      log.error(REQUEST_CONFLICT, EMAIL, SEND_ACTION, RESEND_DELIVERY_FAILED_MESSAGE, ex);
      throw EmailException.of(
          ErrorDefinition.EMAIL_DELIVERY_FAILED, null, HttpStatus.INTERNAL_SERVER_ERROR);
    }
  }

  private boolean canSendWithinDailyQuota() {
    long currentCount =
        rateLimitStore.increment(
            EMAIL_DAILY_LIMIT_NAMESPACE + ":" + currentUtcDate(clock),
            EMAIL_DAILY_LIMIT_CLIENT_KEY,
            durationUntilNextUtcMidnight(clock));

    if (currentCount > emailDailyLimit) {
      log.info(REQUEST_CONFLICT, EMAIL, SEND_ACTION, EMAIL_DAILY_QUOTA_SKIPPED_MESSAGE);
      return false;
    }
    return true;
  }

  private ResendSendEmailRequestDto toResendRequest(EmailMessageDto emailMessageDto) {
    return new ResendSendEmailRequestDto(
        resendEmailProperties.getFrom(),
        emailMessageDto.to(),
        emailMessageDto.subject(),
        emailMessageDto.html(),
        emailMessageDto.text(),
        List.of(ResendInlineLogoAttachment.create()));
  }
}
