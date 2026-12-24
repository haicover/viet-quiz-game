package com.quizgame.controller;

import com.quizgame.dto.FamilyEnterRequest;
import com.quizgame.dto.FamilyStatusResponse;
import com.quizgame.entity.GameshowMode;
import com.quizgame.entity.RoomMatchHistory;
import com.quizgame.service.FamilyAccessService;
import com.quizgame.service.FamilyHistoryService;
import com.quizgame.service.QuestionTableService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoints for the family-only PIN & invite-token gate, gameshow catalog, and Bảng Vàng.
 */
@RestController
@RequestMapping("/api/family")
public class FamilyAuthController {

    private final FamilyAccessService familyAccessService;
    private final FamilyHistoryService familyHistoryService;
    private final QuestionTableService questionTableService;

    public FamilyAuthController(
            FamilyAccessService familyAccessService,
            FamilyHistoryService familyHistoryService,
            QuestionTableService questionTableService
    ) {
        this.familyAccessService = familyAccessService;
        this.familyHistoryService = familyHistoryService;
        this.questionTableService = questionTableService;
    }

    @GetMapping("/tables")
    public QuestionTableService.TableInfo tables(
            @RequestParam GameshowMode gameMode,
            @RequestParam(defaultValue = "ALL") String topic,
            @RequestParam(defaultValue = "QUICK") com.quizgame.entity.FamilyRoom.Variant variant
    ) {
        return questionTableService.getTableInfo(gameMode, topic, variant);
    }

    @GetMapping("/history")
    public List<RoomMatchHistory> history() {
        return familyHistoryService.recentMatches();
    }

    @GetMapping("/status")
    public FamilyStatusResponse status(HttpServletRequest request, Authentication authentication) {
        return familyAccessService.getStatus(request, authentication);
    }

    @PostMapping("/enter")
    public FamilyStatusResponse enter(
            @Valid @RequestBody FamilyEnterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        return familyAccessService.enter(request, httpRequest, httpResponse);
    }

    @PostMapping("/leave")
    public void leave(HttpServletRequest request) {
        familyAccessService.leave(request);
    }

    @GetMapping("/catalog")
    public FamilyStatusResponse.CatalogResponse catalog() {
        return familyAccessService.getCatalog();
    }
}
