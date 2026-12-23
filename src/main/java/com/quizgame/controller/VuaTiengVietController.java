package com.quizgame.controller;

import com.quizgame.dto.VuaTiengVietDtos;
import com.quizgame.service.FamilyAccessService;
import com.quizgame.service.VuaTiengVietGameService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints driving the realtime "Vua Tiếng Việt" 4-round gameshow.
 */
@RestController
@RequestMapping("/api/rooms/{code}/vua-tieng-viet")
public class VuaTiengVietController {

    private final VuaTiengVietGameService vtvService;
    private final FamilyAccessService familyAccessService;

    public VuaTiengVietController(
            VuaTiengVietGameService vtvService,
            FamilyAccessService familyAccessService
    ) {
        this.vtvService = vtvService;
        this.familyAccessService = familyAccessService;
    }

    @PostMapping("/start")
    public VuaTiengVietDtos.VtvStateView start(@PathVariable String code, HttpServletRequest request) {
        return vtvService.startGame(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @GetMapping
    public VuaTiengVietDtos.VtvStateView state(@PathVariable String code, HttpServletRequest request) {
        return vtvService.getState(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/answer")
    public VuaTiengVietDtos.VtvStateView answer(
            @PathVariable String code,
            @RequestBody VuaTiengVietDtos.AnswerRequest body,
            HttpServletRequest request
    ) {
        return vtvService.submitAnswer(code, body.answer(), familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/skip")
    public VuaTiengVietDtos.VtvStateView skip(@PathVariable String code, HttpServletRequest request) {
        return vtvService.skipQuestion(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/next")
    public VuaTiengVietDtos.VtvStateView next(@PathVariable String code, HttpServletRequest request) {
        return vtvService.next(code, familyAccessService.getOrCreateSessionKey(request));
    }
}
