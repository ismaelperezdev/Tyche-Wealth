package com.tychewealth.service.impl;

import com.tychewealth.dto.user.TrustedDeviceResponseDto;
import com.tychewealth.dto.user.UserResponseDto;
import com.tychewealth.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.dto.user.request.UserUpdateRequestDto;
import com.tychewealth.entity.UserEntity;
import com.tychewealth.mapper.user.TrustedDeviceMapper;
import com.tychewealth.mapper.user.UserMapper;
import com.tychewealth.service.UserService;
import com.tychewealth.service.helper.user.UserHelper;
import com.tychewealth.service.helper.user.UserValidationHelper;
import com.tychewealth.service.token.TokenStateStore;
import com.tychewealth.service.trusteddevice.TrustedDeviceManager;
import java.util.List;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Implements authenticated user-account operations and coordinates their security side effects.
 *
 * <p>Uses dedicated helpers for active-user lookup, validation, mapping, and persistence. Password
 * changes and soft deletion revoke the current access token after a successful transaction commit,
 * preventing token-state changes from being applied when the account update itself is rolled back.
 */
@Slf4j
@Service
@AllArgsConstructor
public class UserServiceImpl implements UserService {

  private final UserMapper userMapper;
  private final TrustedDeviceMapper trustedDeviceMapper;
  private final UserHelper userHelper;
  private final UserValidationHelper userValidationHelper;
  private final TokenStateStore tokenStateStore;
  private final TrustedDeviceManager trustedDeviceManager;

  @Override
  public UserResponseDto retrieve(Long userId) {
    return userMapper.toDto(userHelper.findActiveUser(userId));
  }

  @Override
  public List<TrustedDeviceResponseDto> retrieveTrustedDevices(Long userId) {
    userHelper.findActiveUser(userId);
    return trustedDeviceManager.retrieveActiveDevices(userId).stream()
        .map(trustedDeviceMapper::toDto)
        .toList();
  }

  @Override
  public Optional<ResponseCookie> deleteTrustedDevice(Long userId, Long deviceId) {
    userHelper.findActiveUser(userId);
    return trustedDeviceManager.revokeTrustedDevice(userId, deviceId);
  }

  @Override
  @Transactional
  public UserResponseDto update(Long userId, UserUpdateRequestDto updateRequest) {
    UserEntity user = userHelper.findActiveUser(userId);
    userValidationHelper.validateUsernameIsAvailableForUpdate(
        updateRequest.getUsername(), user.getId());

    return userMapper.toDto(userHelper.update(user, updateRequest));
  }

  @Override
  @Transactional
  public Long updatePassword(
      Long userId, String authorizationHeader, UserPasswordUpdateRequestDto updatePasswordRequest) {
    UserEntity user = userHelper.findActiveUser(userId);
    userValidationHelper.validatePasswordUpdate(updatePasswordRequest, user);
    revokeAccessTokenAfterCommit(authorizationHeader);

    return userHelper.updatePassword(user, updatePasswordRequest);
  }

  @Override
  @Transactional
  public Long delete(Long userId, String authorizationHeader) {
    UserEntity user = userHelper.findActiveUser(userId);
    revokeAccessTokenAfterCommit(authorizationHeader);

    return userHelper.softDelete(user);
  }

  private void revokeAccessTokenAfterCommit(String authorizationHeader) {
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      tokenStateStore.revokeAccessTokenIfPresent(authorizationHeader);
      return;
    }

    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            try {
              tokenStateStore.revokeAccessTokenIfPresent(authorizationHeader);
            } catch (Exception ex) {
              log.error("Failed to revoke access token after commit", ex);
            }
          }
        });
  }
}
