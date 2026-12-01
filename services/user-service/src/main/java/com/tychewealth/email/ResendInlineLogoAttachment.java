package com.tychewealth.email;

import com.tychewealth.dto.email.request.ResendAttachmentDto;
import java.io.IOException;
import java.util.Base64;

/** Loads the email logo as a base64-encoded Resend inline attachment. */
final class ResendInlineLogoAttachment {

  private static final String LOGO_RESOURCE = "/templates/email/assets/tyche-wealth-logo.png";
  private static final String LOGO_FILENAME = "tyche-wealth-logo.png";
  private static final String LOGO_CONTENT_ID = "tyche-wealth-logo";

  private ResendInlineLogoAttachment() {}

  static ResendAttachmentDto create() {
    try (var logoStream = ResendInlineLogoAttachment.class.getResourceAsStream(LOGO_RESOURCE)) {
      if (logoStream == null) {
        throw new IllegalStateException("Email logo resource is missing: " + LOGO_RESOURCE);
      }
      return new ResendAttachmentDto(
          Base64.getEncoder().encodeToString(logoStream.readAllBytes()),
          LOGO_FILENAME,
          LOGO_CONTENT_ID);
    } catch (IOException ex) {
      throw new IllegalStateException("Unable to load email logo resource", ex);
    }
  }
}
