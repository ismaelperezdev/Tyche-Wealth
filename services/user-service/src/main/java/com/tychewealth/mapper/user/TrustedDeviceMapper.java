package com.tychewealth.mapper.user;

import com.tychewealth.dto.user.TrustedDeviceResponseDto;
import com.tychewealth.entity.TrustedDeviceEntity;
import com.tychewealth.mapper.GenericMapperConfig;
import org.mapstruct.Mapper;

/** Maps trusted-device persistence entities to the public API representation. */
@Mapper(config = GenericMapperConfig.class)
public interface TrustedDeviceMapper {

  TrustedDeviceResponseDto toDto(TrustedDeviceEntity trustedDevice);
}
