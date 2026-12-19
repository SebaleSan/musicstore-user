package com.duoc.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
    @NotBlank @Email(regexp = EmailFormat.REGEXP, message = EmailFormat.MESSAGE) @Size (max = 100)String email,
    @Pattern(regexp = PasswordFormat.REGEXP, message = PasswordFormat.MESSAGE) String password
){}
