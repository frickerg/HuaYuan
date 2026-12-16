package io.mugen.huayuan.review;

import org.springframework.web.bind.annotation.*;

import io.mugen.huayuan.progress.ProgressService;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api")
public class ReviewController {

    public record GradeRequest(@NotNull Grade grade) {
    }

    private final ReviewService reviews;
    private final ProgressService progress;

    public ReviewController(ReviewService reviews, ProgressService progress) {
        this.reviews = reviews;
        this.progress = progress;
    }

    @GetMapping("/session/next")
    public ReviewService.Next next() {
        return reviews.next();
    }

    @PostMapping("/reviews/{cardId}")
    public ReviewService.ReviewResult grade(@PathVariable int cardId, @RequestBody @jakarta.validation.Valid GradeRequest request) {
        return reviews.grade(cardId, request.grade());
    }

    @PostMapping("/session/intro-seen")
    public void introSeen() {
        progress.markIntroSeen();
    }

    @PostMapping("/grammar/{id}/seen")
    public void grammarSeen(@PathVariable String id) {
        reviews.markGrammarIntroduced(id);
    }

    @GetMapping("/practice/next")
    public ReviewService.Next practice(@RequestParam int dialogueId) {
        return reviews.nextPractice(dialogueId);
    }
}
