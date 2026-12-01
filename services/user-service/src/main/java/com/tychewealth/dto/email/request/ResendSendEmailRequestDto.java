package com.tychewealth.dto.email.request;

import java.util.List;

/** Request body matching the payload expected by the Resend email API. */
public record ResendSendEmailRequestDto(
    String from,
    String to,
    String subject,
    String html,
    String text,
    List<ResendAttachmentDto> attachments) {

  public ResendSendEmailRequestDto(
      String from, String to, String subject, String html, String text) {
    this(from, to, subject, html, text, List.of());
  }
}
