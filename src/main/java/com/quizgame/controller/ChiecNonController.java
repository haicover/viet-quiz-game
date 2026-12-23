package com.quizgame.controller;

import com.quizgame.dto.ChiecNonDtos;
import com.quizgame.service.ChiecNonGameService;
import com.quizgame.service.FamilyAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints driving the realtime "Chiếc nón kỳ diệu" gameshow.
 */
@RestController
@RequestMapping("/api/rooms/{code}/chiec-non")
public class ChiecNonController {

    private final ChiecNonGameService service;
    private final FamilyAccessService familyAccessService;

    public ChiecNonController(ChiecNonGameService service, FamilyAccessService familyAccessService) {
        this.service = service;
        this.familyAccessService = familyAccessService;
    }

    @PostMapping("/start")
    public ChiecNonDtos.ChiecNonStateView start(@PathVariable String code, HttpServletRequest request) {
        return service.startGame(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @GetMapping
    public ChiecNonDtos.ChiecNonStateView state(@PathVariable String code, HttpServletRequest request) {
        return service.getState(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/spin")
    public ChiecNonDtos.ChiecNonStateView spin(@PathVariable String code, HttpServletRequest request) {
        return service.spin(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/letter")
    public ChiecNonDtos.ChiecNonStateView letter(
            @PathVariable String code,
            @RequestBody ChiecNonDtos.LetterRequest body,
            HttpServletRequest request
    ) {
        return service.guessLetter(code, body.letter(), familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/solve")
    public ChiecNonDtos.ChiecNonStateView solve(
            @PathVariable String code,
            @RequestBody ChiecNonDtos.SolveRequest body,
            HttpServletRequest request
    ) {
        return service.solvePuzzle(code, body.answer(), familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/skip-turn")
    public ChiecNonDtos.ChiecNonStateView skipTurn(@PathVariable String code, HttpServletRequest request) {
        return service.skipTurn(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/next")
    public ChiecNonDtos.ChiecNonStateView next(@PathVariable String code, HttpServletRequest request) {
        return service.nextRound(code, familyAccessService.getOrCreateSessionKey(request));
    }
}
