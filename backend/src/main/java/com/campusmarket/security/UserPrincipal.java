package com.campusmarket.security;

import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.campusmarket.domain.CampusStatus;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserRole;
import com.campusmarket.domain.UserStatus;

/**
 * 存入 Session 的已认证用户信息，不包含联系方式。
 */
public record UserPrincipal(
        Long id,
        String email,
        String nickname,
        String password,
        UserRole role,
        UserStatus status,
        CampusStatus campusStatus
) implements UserDetails {

    public static UserPrincipal from(User user) {
        return new UserPrincipal(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getPasswordHash(),
                user.getRole(),
                user.getStatus(),
                user.getCampusStatus()
        );
    }

    @Override
    public List<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return status == UserStatus.ACTIVE;
    }
}
