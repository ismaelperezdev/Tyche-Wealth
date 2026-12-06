package com.tychewealth.repository;

import com.tychewealth.entity.TrustedDeviceEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TrustedDeviceRepository extends JpaRepository<TrustedDeviceEntity, Long> {

  long countByUserIdAndExpiresAtAfterAndRevokedAtIsNull(Long userId, Instant expiresAt);

  @Modifying
  @Query(
      "update TrustedDeviceEntity device set device.revokedAt = :revokedAt "
          + "where device.user.id = :userId and device.expiresAt < :expiresAt "
          + "and device.revokedAt is null")
  int revokeExpiredDevices(
      @Param("userId") Long userId,
      @Param("expiresAt") Instant expiresAt,
      @Param("revokedAt") Instant revokedAt);

  Optional<TrustedDeviceEntity> findByUserIdAndTokenHashAndExpiresAtAfterAndRevokedAtIsNull(
      Long userId, String tokenHash, Instant expiresAt);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select device from TrustedDeviceEntity device "
          + "where device.user.id = :userId and device.tokenHash = :tokenHash "
          + "and device.expiresAt > :expiresAt and device.revokedAt is null")
  Optional<TrustedDeviceEntity> findActiveByUserIdAndTokenHashForUpdate(
      @Param("userId") Long userId,
      @Param("tokenHash") String tokenHash,
      @Param("expiresAt") Instant expiresAt);

  List<TrustedDeviceEntity> findByUserIdAndExpiresAtAfterAndRevokedAtIsNullOrderByCreatedAtDesc(
      Long userId, Instant expiresAt);

  Optional<TrustedDeviceEntity> findByIdAndUserIdAndExpiresAtAfterAndRevokedAtIsNull(
      Long id, Long userId, Instant expiresAt);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select device from TrustedDeviceEntity device "
          + "where device.id = :id and device.user.id = :userId "
          + "and device.expiresAt > :expiresAt and device.revokedAt is null")
  Optional<TrustedDeviceEntity> findActiveByIdAndUserIdForUpdate(
      @Param("id") Long id, @Param("userId") Long userId, @Param("expiresAt") Instant expiresAt);
}
