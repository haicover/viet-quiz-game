package com.quizgame.controller;

import com.quizgame.dto.MillionaireDtos;
import com.quizgame.service.FamilyAccessService;
import com.quizgame.service.MillionaireGameService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints driving the realtime "Ai là triệu phú" gameshow inside a family room.
 */
@RestController
@RequestMapping("/api/rooms/{code}/millionaire")
public class MillionaireController {

    private final MillionaireGameService millionaireGameService;
    private final FamilyAccessService familyAccessService;

    public MillionaireController(
            MillionaireGameService millionaireGameService,
            FamilyAccessService familyAccessService
    ) {
        this.millionaireGameService = millionaireGameService;
        this.familyAccessService = familyAccessService;
    }

    @PostMapping("/start")
    public MillionaireDtos.MillionaireStateView start(
            @PathVariable String code,
            HttpServletRequest request
    ) {
        return millionaireGameService.startGame(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @GetMapping
    public MillionaireDtos.MillionaireStateView state(
            @PathVariable String code,
            HttpServletRequest request
    ) {
        return millionaireGameService.getState(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/answer")
    public MillionaireDtos.MillionaireStateView answer(
            @PathVariable String code,
            @RequestBody MillionaireDtos.AnswerRequest body,
            HttpServletRequest request
    ) {
        return millionaireGameService.submitAnswer(code, body.choice(), familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/next")
    public MillionaireDtos.MillionaireStateView next(
            @PathVariable String code,
            HttpServletRequest request
    ) {
        return millionaireGameService.nextQuestion(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/walk-away")
    public MillionaireDtos.MillionaireStateView walkAway(
            @PathVariable String code,
            HttpServletRequest request
    ) {
        return millionaireGameService.walkAway(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/lifeline")
    public MillionaireDtos.MillionaireStateView lifeline(
            @PathVariable String code,
            @RequestBody MillionaireDtos.LifelineRequest body,
            HttpServletRequest request
    ) {
        return millionaireGameService.useLifeline(code, body.type(), familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/vote")
    public MillionaireDtos.MillionaireStateView vote(
            @PathVariable String code,
            @RequestBody MillionaireDtos.VoteRequest body,
            HttpServletRequest request
    ) {
        return millionaireGameService.castVote(code, body.choice(), familyAccessService.getOrCreateSessionKey(request));
    }
}
