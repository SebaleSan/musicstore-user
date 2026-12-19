package com.duoc.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.duoc.user.model.Role;

public record UserUpdateRequest(
    @NotBlank @Email(regexp = EmailFormat.REGEXP, message = EmailFormat.MESSAGE) @Size (max = 100)String email,
    @Pattern(regexp = PasswordFormat.REGEXP, message = PasswordFormat.MESSAGE) String password,
    @NotNull Role role
) {
    
}
