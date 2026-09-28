package com.juancordoba.complice_app.dto;

import com.juancordoba.complice_app.entity.User;

import java.time.LocalDateTime;

public class CurrentUserResponse {

    public enum CoupleStatus {
        NONE, PENDING, ACTIVE
    }

    private Long id;
    private String name;
    private String email;
    private User.Plan plan;
    private CoupleStatus coupleStatus;
    // Solo si coupleStatus es ACTIVE
    private String partnerName;
    // Solo si coupleStatus es PENDING
    private String inviteCode;
    private LocalDateTime inviteExpiresAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public User.Plan getPlan() { return plan; }
    public void setPlan(User.Plan plan) { this.plan = plan; }

    public CoupleStatus getCoupleStatus() { return coupleStatus; }
    public void setCoupleStatus(CoupleStatus coupleStatus) { this.coupleStatus = coupleStatus; }

    public String getPartnerName() { return partnerName; }
    public void setPartnerName(String partnerName) { this.partnerName = partnerName; }

    public String getInviteCode() { return inviteCode; }
    public void setInviteCode(String inviteCode) { this.inviteCode = inviteCode; }

    public LocalDateTime getInviteExpiresAt() { return inviteExpiresAt; }
    public void setInviteExpiresAt(LocalDateTime inviteExpiresAt) { this.inviteExpiresAt = inviteExpiresAt; }
}
