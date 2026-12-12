package com.tychewealth.security.support;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Resolves a forwarded client IP only when the request presents the configured BFF secret. */
public class TrustedClientIpResolver {
  public static final String CLIENT_IP_HEADER = "X-Tyche-Client-IP";
  public static final String INTERNAL_SECRET_HEADER = "X-Tyche-Internal-Secret";

  private final byte[] sharedSecret;

  public TrustedClientIpResolver(String sharedSecret) {
    this.sharedSecret =
        sharedSecret == null ? new byte[0] : sharedSecret.getBytes(StandardCharsets.UTF_8);
  }

  public String resolve(HttpServletRequest request) {
    String forwardedIp = request.getHeader(CLIENT_IP_HEADER);
    if (hasValidSecret(request) && isIpAddress(forwardedIp)) {
      return forwardedIp;
    }
    return request.getRemoteAddr();
  }

  private boolean hasValidSecret(HttpServletRequest request) {
    if (sharedSecret.length == 0) {
      return false;
    }

    String providedSecret = request.getHeader(INTERNAL_SECRET_HEADER);
    return providedSecret != null
        && MessageDigest.isEqual(sharedSecret, providedSecret.getBytes(StandardCharsets.UTF_8));
  }

  private boolean isIpAddress(String value) {
    if (value == null || value.isBlank()) {
      return false;
    }

    try {
      if (value.indexOf(':') >= 0) {
        if (!value.matches("[0-9a-fA-F:]+")) {
          return false;
        }
        return InetAddress.getByName(value).getAddress().length == 16;
      }

      String[] octets = value.split("\\.", -1);
      if (octets.length != 4) {
        return false;
      }
      for (String octet : octets) {
        if (octet.isEmpty()
            || !octet.chars().allMatch(Character::isDigit)
            || Integer.parseInt(octet) > 255) {
          return false;
        }
      }
      return true;
    } catch (UnknownHostException | NumberFormatException exception) {
      return false;
    }
  }
}
