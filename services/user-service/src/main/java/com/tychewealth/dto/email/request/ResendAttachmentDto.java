package com.tychewealth.dto.email.request;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Inline attachment included in a Resend email request. */
public record ResendAttachmentDto(
    String content, String filename, @JsonProperty("content_id") String contentId) {}
