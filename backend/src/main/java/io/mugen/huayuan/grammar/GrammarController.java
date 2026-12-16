package io.mugen.huayuan.grammar;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import io.mugen.huayuan.content.ContentService;
import io.mugen.huayuan.content.Views.GrammarPointView;
import io.mugen.huayuan.progress.ProgressService;

@RestController
@RequestMapping("/api/grammar")
public class GrammarController {

    private final ContentService content;
    private final ProgressService progress;

    public GrammarController(ContentService content, ProgressService progress) {
        this.content = content;
        this.progress = progress;
    }

    /** Grammar points that have been introduced, or that belong to a complete unit. */
    @GetMapping
    public List<GrammarPointView> introduced() {
        return content.units().stream()
                .flatMap(u -> content.grammarPoints(u.id()).stream()
                        .filter(g -> g.introduced() || progress.isComplete(u.id())))
                .toList();
    }
}
