package com.quizgame.controller;

import com.quizgame.dto.NhanhNhuChopDtos;
import com.quizgame.service.FamilyAccessService;
import com.quizgame.service.NhanhNhuChopGameService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints driving the realtime "Nhanh như chớp" gameshow.
 */
@RestController
@RequestMapping("/api/rooms/{code}/nhanh-nhu-chop")
public class NhanhNhuChopController {

    private final NhanhNhuChopGameService service;
    private final FamilyAccessService familyAccessService;

    public NhanhNhuChopController(NhanhNhuChopGameService service, FamilyAccessService familyAccessService) {
        this.service = service;
        this.familyAccessService = familyAccessService;
    }

    @PostMapping("/start")
    public NhanhNhuChopDtos.NhanhStateView start(@PathVariable String code, HttpServletRequest request) {
        return service.startGame(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @GetMapping
    public NhanhNhuChopDtos.NhanhStateView state(@PathVariable String code, HttpServletRequest request) {
        return service.getState(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/answer")
    public NhanhNhuChopDtos.NhanhStateView answer(
            @PathVariable String code,
            @RequestBody NhanhNhuChopDtos.AnswerRequest body,
            HttpServletRequest request
    ) {
        return service.submitAnswer(code, body.choice(), familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/finish")
    public NhanhNhuChopDtos.NhanhStateView finish(@PathVariable String code, HttpServletRequest request) {
        return service.finish(code, familyAccessService.getOrCreateSessionKey(request));
    }
}
