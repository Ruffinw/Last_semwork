package com.finwise.api.repository;

import com.finwise.api.domain.UserAvatar;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface UserAvatarRepository extends JpaRepository<UserAvatar, UUID> {}
