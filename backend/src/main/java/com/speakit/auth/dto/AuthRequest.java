package com.speakit.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AuthRequest {
    public interface OnRegister {}

    private String fullName;

    @NotBlank(message = "Username is required")
    private String username;

    @NotBlank(message = "Email is required", groups = OnRegister.class)
    @Email(message = "Email must be valid", groups = OnRegister.class)
    private String email;

    private String phoneNumber;

    @NotBlank(message = "Password is required")
    private String password;
}
