package com.duoc.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import com.duoc.user.model.Role;

public record UserCreateRequest(
    @NotBlank @Size (min = 3, max = 50)
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "El nombre de usuario solo puede contener letras, números y guiones bajos")String username,
    @NotBlank @Email(regexp = EmailFormat.REGEXP, message = EmailFormat.MESSAGE) @Size (max = 100)String email,
    @NotBlank @Pattern(regexp = PasswordFormat.REGEXP, message = PasswordFormat.MESSAGE) String password,
    @NotNull Role role
    
){}