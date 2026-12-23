package com.quizgame.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Singleton configuration for family-only invite token, PIN, and branding.
 */
@Entity
@Table(name = "family_settings")
public class FamilySettings {

    public static final short SINGLETON_ID = 1;

    @Id
    @Column(name = "id")
    private Short id = SINGLETON_ID;

    @Column(name = "family_title", nullable = false, length = 120)
    private String familyTitle = "Nhà Mình Vui";

    @Column(name = "invite_token_hash", length = 255)
    private String inviteTokenHash;

    @Column(name = "pin_hash", length = 255)
    private String pinHash;

    @Column(name = "require_invite_token", nullable = false)
    private boolean requireInviteToken;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FamilySettings() {
    }

    public FamilySettings(String familyTitle, String inviteTokenHash, String pinHash, boolean requireInviteToken, Instant updatedAt) {
        this.id = SINGLETON_ID;
        this.familyTitle = familyTitle;
        this.inviteTokenHash = inviteTokenHash;
        this.pinHash = pinHash;
        this.requireInviteToken = requireInviteToken;
        this.updatedAt = updatedAt;
    }

    public Short getId() {
        return id;
    }

    public String getFamilyTitle() {
        return familyTitle;
    }

    public void setFamilyTitle(String familyTitle) {
        this.familyTitle = familyTitle;
    }

    public String getInviteTokenHash() {
        return inviteTokenHash;
    }

    public void setInviteTokenHash(String inviteTokenHash) {
        this.inviteTokenHash = inviteTokenHash;
    }

    public String getPinHash() {
        return pinHash;
    }

    public void setPinHash(String pinHash) {
        this.pinHash = pinHash;
    }

    public boolean isRequireInviteToken() {
        return requireInviteToken;
    }

    public void setRequireInviteToken(boolean requireInviteToken) {
        this.requireInviteToken = requireInviteToken;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
