package com.riyaz.ecom.userauthservice.models;

import com.riyaz.ecom.userauthservice.dtos.UserDto;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserDtoMapper {
    UserDto toDto(User user);
    User toEntity(UserDto userDto);
}
