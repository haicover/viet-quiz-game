package com.quizgame.controller;

import com.quizgame.dto.ImageGuessDtos;
import com.quizgame.service.FamilyAccessService;
import com.quizgame.service.ImageGuessGameService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints driving the realtime "Nhìn hình bắt chữ" gameshow inside a family room.
 */
@RestController
@RequestMapping("/api/rooms/{code}/image-guess")
public class ImageGuessController {

    private final ImageGuessGameService imageGuessGameService;
    private final FamilyAccessService familyAccessService;

    public ImageGuessController(
            ImageGuessGameService imageGuessGameService,
            FamilyAccessService familyAccessService
    ) {
        this.imageGuessGameService = imageGuessGameService;
        this.familyAccessService = familyAccessService;
    }

    @PostMapping("/start")
    public ImageGuessDtos.ImageGuessStateView start(@PathVariable String code, HttpServletRequest request) {
        return imageGuessGameService.startGame(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @GetMapping
    public ImageGuessDtos.ImageGuessStateView state(@PathVariable String code, HttpServletRequest request) {
        return imageGuessGameService.getState(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/guess")
    public ImageGuessDtos.ImageGuessStateView guess(
            @PathVariable String code,
            @RequestBody ImageGuessDtos.GuessRequest body,
            HttpServletRequest request
    ) {
        return imageGuessGameService.submitGuess(code, body.answer(), familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/hint")
    public ImageGuessDtos.ImageGuessStateView hint(@PathVariable String code, HttpServletRequest request) {
        return imageGuessGameService.revealHint(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/approve")
    public ImageGuessDtos.ImageGuessStateView approve(
            @PathVariable String code,
            @RequestBody ImageGuessDtos.ApproveRequest body,
            HttpServletRequest request
    ) {
        return imageGuessGameService.approvePlayerGuess(code, body.playerId(), familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/skip")
    public ImageGuessDtos.ImageGuessStateView skip(@PathVariable String code, HttpServletRequest request) {
        return imageGuessGameService.skipQuestion(code, familyAccessService.getOrCreateSessionKey(request));
    }

    @PostMapping("/next")
    public ImageGuessDtos.ImageGuessStateView next(@PathVariable String code, HttpServletRequest request) {
        return imageGuessGameService.nextQuestion(code, familyAccessService.getOrCreateSessionKey(request));
    }
}
