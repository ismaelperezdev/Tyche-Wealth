package com.tychewealth.service.trusteddevice;

import com.tychewealth.entity.TrustedDeviceEntity;
import com.tychewealth.entity.UserEntity;
import com.tychewealth.error.exception.AuthException;
import com.tychewealth.error.handler.ErrorDefinition;
import com.tychewealth.repository.TrustedDeviceRepository;
import com.tychewealth.repository.UserRepository;
import com.tychewealth.utils.Utils;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Manages trusted-device credentials used to recognize previously verified login devices.
 *
 * <p>Stores only SHA-256 token hashes, refreshes existing device records, enforces the per-user
 * device limit, and creates secure HTTP-only cookies with the configured security attributes.
 * Expired devices are revoked before limit checks so stale credentials do not consume capacity.
 */
@Component
public class TrustedDeviceManager {

  private static final String TRUSTED_DEVICE_COOKIE_NAME = "trusted_device";
  private static final int MAX_TRUSTED_DEVICES_PER_USER = 3;
  private static final Duration TRUSTED_DEVICE_MAX_AGE = Duration.ofDays(30);

  private final TrustedDeviceRepository trustedDeviceRepository;
  private final UserRepository userRepository;
  private final boolean secureCookies;

  public TrustedDeviceManager(
      TrustedDeviceRepository trustedDeviceRepository,
      UserRepository userRepository,
      @Value("${app.security.cookies.secure:true}") boolean secureCookies) {
    this.trustedDeviceRepository = trustedDeviceRepository;
    this.userRepository = userRepository;
    this.secureCookies = secureCookies;
  }

  @Transactional
  public ResponseCookie createTrustedDeviceCookie(UserEntity user) {
    Instant now = Instant.now();
    String trustedDeviceToken = extractTrustedDeviceToken().orElse(null);

    if (StringUtils.hasText(trustedDeviceToken)) {
      Optional<TrustedDeviceEntity> existingTrustedDevice =
          trustedDeviceRepository.findActiveByUserIdAndTokenHashForUpdate(
              user.getId(), Utils.sha256Hex(trustedDeviceToken), now);

      if (existingTrustedDevice.isPresent()) {
        TrustedDeviceEntity trustedDevice = existingTrustedDevice.get();
        trustedDevice.setExpiresAt(now.plus(TRUSTED_DEVICE_MAX_AGE));
        trustedDevice.setLastUsedAt(now);
        trustedDeviceRepository.save(trustedDevice);
        return buildTrustedDeviceCookie(trustedDeviceToken, TRUSTED_DEVICE_MAX_AGE);
      }
    }

    userRepository
        .findByIdForUpdate(user.getId())
        .orElseThrow(
            () -> new AuthException(ErrorDefinition.UNAUTHORIZED, null, HttpStatus.UNAUTHORIZED));
    validateTrustedDeviceLimit(user.getId(), now);

    trustedDeviceToken = UUID.randomUUID().toString();
    TrustedDeviceEntity trustedDevice = new TrustedDeviceEntity();
    trustedDevice.setUser(user);
    trustedDevice.setTokenHash(Utils.sha256Hex(trustedDeviceToken));
    trustedDevice.setExpiresAt(now.plus(TRUSTED_DEVICE_MAX_AGE));
    trustedDevice.setLastUsedAt(now);
    trustedDeviceRepository.save(trustedDevice);

    return buildTrustedDeviceCookie(trustedDeviceToken, TRUSTED_DEVICE_MAX_AGE);
  }

  public ResponseCookie buildTrustedDeviceCookie(String trustedDeviceToken, Duration maxAge) {
    return ResponseCookie.from(TRUSTED_DEVICE_COOKIE_NAME, trustedDeviceToken)
        .httpOnly(true)
        .secure(secureCookies)
        .sameSite("Lax")
        .path("/")
        .maxAge(maxAge)
        .build();
  }

  public void validateTrustedDeviceLimit(Long userId, Instant now) {
    trustedDeviceRepository.revokeExpiredDevices(userId, now, now);

    if (trustedDeviceRepository.countByUserIdAndExpiresAtAfterAndRevokedAtIsNull(userId, now)
        >= MAX_TRUSTED_DEVICES_PER_USER) {
      throw new AuthException(
          ErrorDefinition.AUTH_TRUSTED_DEVICE_LIMIT_REACHED, null, HttpStatus.CONFLICT);
    }
  }

  @Transactional
  public boolean hasReachedTrustedDeviceLimit(Long userId) {
    Instant now = Instant.now();
    trustedDeviceRepository.revokeExpiredDevices(userId, now, now);
    return trustedDeviceRepository.countByUserIdAndExpiresAtAfterAndRevokedAtIsNull(userId, now)
        >= MAX_TRUSTED_DEVICES_PER_USER;
  }

  public boolean isTrustedCurrentDevice(UserEntity user) {
    Instant now = Instant.now();
    return extractTrustedDeviceToken()
        .map(Utils::sha256Hex)
        .flatMap(
            tokenHash ->
                trustedDeviceRepository.findByUserIdAndTokenHashAndExpiresAtAfterAndRevokedAtIsNull(
                    user.getId(), tokenHash, now))
        .isPresent();
  }

  @Transactional
  public Optional<ResponseCookie> renewTrustedDeviceForLogin(UserEntity user) {
    Optional<String> trustedDeviceToken = extractTrustedDeviceToken();
    if (trustedDeviceToken.isEmpty()) {
      return Optional.empty();
    }

    Instant now = Instant.now();
    Optional<TrustedDeviceEntity> trustedDevice =
        trustedDeviceRepository.findActiveByUserIdAndTokenHashForUpdate(
            user.getId(), Utils.sha256Hex(trustedDeviceToken.get()), now);
    if (trustedDevice.isEmpty()) {
      return Optional.empty();
    }

    TrustedDeviceEntity device = trustedDevice.get();
    device.setLastUsedAt(now);
    device.setExpiresAt(now.plus(TRUSTED_DEVICE_MAX_AGE));
    trustedDeviceRepository.save(device);

    return Optional.of(buildTrustedDeviceCookie(trustedDeviceToken.get(), TRUSTED_DEVICE_MAX_AGE));
  }

  public List<TrustedDeviceEntity> retrieveActiveDevices(Long userId) {
    return trustedDeviceRepository
        .findByUserIdAndExpiresAtAfterAndRevokedAtIsNullOrderByCreatedAtDesc(userId, Instant.now());
  }

  @Transactional
  public Optional<ResponseCookie> revokeTrustedDevice(Long userId, Long deviceId) {
    Instant now = Instant.now();
    Optional<TrustedDeviceEntity> matchingDevice =
        trustedDeviceRepository.findActiveByIdAndUserIdForUpdate(deviceId, userId, now);
    if (matchingDevice.isEmpty()) {
      return Optional.empty();
    }

    TrustedDeviceEntity trustedDevice = matchingDevice.get();

    trustedDevice.setRevokedAt(now);

    Optional<String> currentToken = extractTrustedDeviceToken();
    if (currentToken.isPresent()
        && trustedDevice.getTokenHash().equals(Utils.sha256Hex(currentToken.get()))) {
      return Optional.of(buildTrustedDeviceCookie(currentToken.get(), Duration.ZERO));
    }

    return Optional.empty();
  }

  private Optional<String> extractTrustedDeviceToken() {
    ServletRequestAttributes requestAttributes =
        (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
    if (requestAttributes == null) {
      return Optional.empty();
    }

    Cookie[] cookies = requestAttributes.getRequest().getCookies();
    if (cookies == null) {
      return Optional.empty();
    }

    return Arrays.stream(cookies)
        .filter(cookie -> TRUSTED_DEVICE_COOKIE_NAME.equals(cookie.getName()))
        .map(Cookie::getValue)
        .filter(value -> value != null && !value.isBlank())
        .findFirst();
  }
}
