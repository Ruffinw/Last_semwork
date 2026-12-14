package com.finwise.api.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "user_avatars")
@Getter @Setter @NoArgsConstructor
public class UserAvatar {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "avatar_data", nullable = false, columnDefinition = "TEXT")
    private String avatarData;
}
