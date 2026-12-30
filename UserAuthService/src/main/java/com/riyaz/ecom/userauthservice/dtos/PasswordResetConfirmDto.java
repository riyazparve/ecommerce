package com.riyaz.ecom.userauthservice.dtos;

import lombok.Data;

@Data
public class PasswordResetConfirmDto {
    private String token;
    private String newPassword;
}
