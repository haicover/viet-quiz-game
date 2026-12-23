package com.quizgame.controller;

import com.quizgame.entity.FamilySettings;
import com.quizgame.repository.FamilySettingsRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;

/**
 * Admin endpoints for live-updating family privacy settings (title, PIN, invite token)
 * without editing .env or restarting the server.
 */
@RestController
@RequestMapping("/api/admin/family-settings")
public class AdminFamilySettingsController {

    private final FamilySettingsRepository settingsRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public AdminFamilySettingsController(
            FamilySettingsRepository settingsRepository,
            PasswordEncoder passwordEncoder,
            Clock clock
    ) {
        this.settingsRepository = settingsRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public record SettingsView(
            String familyTitle,
            boolean hasPin,
            boolean hasInviteToken,
            boolean requireInviteToken,
            Instant updatedAt
    ) {
    }

    public record UpdateSettingsRequest(
            @Size(max = 120) String familyTitle,
            @Pattern(regexp = "^$|^\\d{4,6}$", message = "Mã PIN phải gồm 4 đến 6 chữ số") String newPin,
            @Size(max = 128) String newInviteToken,
            Boolean clearInviteToken,
            Boolean requireInviteToken
    ) {
    }

    @GetMapping
    public SettingsView get() {
        FamilySettings s = settingsRepository.findById(FamilySettings.SINGLETON_ID)
                .orElseGet(() -> new FamilySettings("Nhà Mình Vui", null, null, false, Instant.now(clock)));
        return new SettingsView(
                s.getFamilyTitle(),
                s.getPinHash() != null,
                s.getInviteTokenHash() != null,
                s.isRequireInviteToken(),
                s.getUpdatedAt()
        );
    }

    @PutMapping
    @Transactional
    public SettingsView update(@Valid @RequestBody UpdateSettingsRequest req) {
        FamilySettings s = settingsRepository.findById(FamilySettings.SINGLETON_ID)
                .orElseGet(() -> new FamilySettings("Nhà Mình Vui", null, null, false, Instant.now(clock)));

        if (req.familyTitle() != null && !req.familyTitle().isBlank()) {
            s.setFamilyTitle(req.familyTitle().trim());
        }
        if (req.newPin() != null && !req.newPin().isBlank()) {
            s.setPinHash(passwordEncoder.encode(req.newPin().trim()));
        }
        if (Boolean.TRUE.equals(req.clearInviteToken())) {
            s.setInviteTokenHash(null);
            s.setRequireInviteToken(false);
        } else if (req.newInviteToken() != null && !req.newInviteToken().isBlank()) {
            s.setInviteTokenHash(passwordEncoder.encode(req.newInviteToken().trim()));
        }
        if (req.requireInviteToken() != null) {
            s.setRequireInviteToken(Boolean.TRUE.equals(req.requireInviteToken()) && s.getInviteTokenHash() != null);
        }
        s.setUpdatedAt(Instant.now(clock));
        settingsRepository.save(s);

        return new SettingsView(
                s.getFamilyTitle(),
                s.getPinHash() != null,
                s.getInviteTokenHash() != null,
                s.isRequireInviteToken(),
                s.getUpdatedAt()
        );
    }
}
