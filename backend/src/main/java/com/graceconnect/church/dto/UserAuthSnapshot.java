package com.graceconnect.church.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserAuthSnapshot {
    private String email;
    private String role;
    private List<String> permissions;
    private boolean active;
    private boolean exists;

    public static UserAuthSnapshot missing(String email) {
        return UserAuthSnapshot.builder()
                .email(email)
                .role(null)
                .permissions(List.of())
                .active(false)
                .exists(false)
                .build();
    }
}
