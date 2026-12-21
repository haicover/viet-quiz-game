package com.quizgame.controller;

import com.quizgame.dto.AdminQuestionView;
import com.quizgame.dto.AuditLogView;
import com.quizgame.dto.CreateUserRequest;
import com.quizgame.dto.UpdateQuestionStatusRequest;
import com.quizgame.dto.UserProfileResponse;
import com.quizgame.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Administrative endpoints restricted to ROLE_ADMIN with audit logging.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @PostMapping("/users")
    public ResponseEntity<UserProfileResponse> createUser(
            @Valid @RequestBody CreateUserRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(adminService.createUser(request, authentication.getName()));
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserProfileResponse>> listUsers() {
        return ResponseEntity.ok(adminService.listUsers());
    }

    @GetMapping("/questions")
    public ResponseEntity<List<AdminQuestionView>> listQuestions() {
        return ResponseEntity.ok(adminService.listQuestions());
    }

    @PatchMapping("/questions/{questionId}/status")
    public ResponseEntity<AdminQuestionView> updateQuestionStatus(
            @PathVariable Long questionId,
            @Valid @RequestBody UpdateQuestionStatusRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                adminService.updateQuestionStatus(questionId, request.active(), authentication.getName())
        );
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<List<AuditLogView>> listAuditLogs() {
        return ResponseEntity.ok(adminService.listRecentAuditLogs());
    }
}
