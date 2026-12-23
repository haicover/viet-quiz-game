package com.quizgame.config;

import com.quizgame.entity.FamilySettings;
import com.quizgame.repository.FamilySettingsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * Seeds the singleton family_settings row on first boot.
 */
@Component
public class FamilyBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FamilyBootstrapRunner.class);
    private static final String DEFAULT_DEV_PIN = "2026";

    private final FamilySettingsRepository settingsRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String familyTitle;
    private final String familyPin;
    private final String inviteToken;
    private final boolean requireInviteToken;

    public FamilyBootstrapRunner(
            FamilySettingsRepository settingsRepository,
            PasswordEncoder passwordEncoder,
            Clock clock,
            @Value("${app.family.title:Nhà Mình Vui}") String familyTitle,
            @Value("${app.family.pin:}") String familyPin,
            @Value("${app.family.invite-token:}") String inviteToken,
            @Value("${app.family.require-invite-token:false}") boolean requireInviteToken
    ) {
        this.settingsRepository = settingsRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.familyTitle = familyTitle;
        this.familyPin = familyPin;
        this.inviteToken = inviteToken;
        this.requireInviteToken = requireInviteToken;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (settingsRepository.existsById(FamilySettings.SINGLETON_ID)) {
            return;
        }
        String effectivePin = (familyPin == null || familyPin.isBlank()) ? DEFAULT_DEV_PIN : familyPin.trim();
        String inviteHash = (inviteToken == null || inviteToken.isBlank())
                ? null
                : passwordEncoder.encode(inviteToken.trim());

        if (familyPin == null || familyPin.isBlank()) {
            log.warn("FAMILY_PIN is not configured. Using default PIN '2026' — please change it in .env or Admin settings.");
        }

        FamilySettings settings = new FamilySettings(
                (familyTitle == null || familyTitle.isBlank()) ? "Nhà Mình Vui" : familyTitle.trim(),
                inviteHash,
                passwordEncoder.encode(effectivePin),
                requireInviteToken && inviteHash != null,
                Instant.now(clock)
        );
        settingsRepository.save(settings);
        log.info("Initialized family settings: title='{}', requireInviteToken={}", settings.getFamilyTitle(), settings.isRequireInviteToken());
    }
}
