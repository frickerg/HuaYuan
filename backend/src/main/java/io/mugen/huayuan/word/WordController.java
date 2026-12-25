package io.mugen.huayuan.word;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/words")
public class WordController {
    private final WordService wordService;

    public WordController(WordService wordService) {
        this.wordService = wordService;
    }

    @GetMapping
    public List<WordResponse> list(@RequestParam(required = false) String q) {
        return wordService.findAll(q);
    }

    @GetMapping("/{id}")
    public WordResponse get(@PathVariable Long id) {
        return wordService.findById(id);
    }

    @GetMapping("/with-sentences")
    public List<WordWithSentences> listWithSentences() {
        return wordService.findAllWithSentences();
    }

    @PostMapping
    public ResponseEntity<WordResponse> create(@Valid @RequestBody CreateWordRequest request) {
        WordResponse created = wordService.create(request);
        return ResponseEntity.created(URI.create("/api/words/" + created.id())).body(created);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        wordService.delete(id);
    }
}
