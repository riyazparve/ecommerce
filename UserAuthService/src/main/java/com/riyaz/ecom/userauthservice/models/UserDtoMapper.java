package com.riyaz.ecom.userauthservice.models;

import com.riyaz.ecom.userauthservice.dtos.RoleDto;
import com.riyaz.ecom.userauthservice.dtos.UserDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface UserDtoMapper {
    UserDto toDto(User user);

    @Mapping(target = "creationDate", ignore = true)
    @Mapping(target = "modificationDate", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "phoneNumber", ignore = true)
    @Mapping(target = "password", ignore = true)
    User toEntity(UserDto userDto);

    @Mapping(target = "creationDate", ignore = true)
    @Mapping(target = "modificationDate", ignore = true)
    @Mapping(target = "status", ignore = true)
    Role toEntity(RoleDto roleDto);
}
