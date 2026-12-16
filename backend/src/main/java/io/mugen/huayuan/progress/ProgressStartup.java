package io.mugen.huayuan.progress;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** After the content import: a learner on a switched-off unit moves on, so every page agrees from the start. */
@Component
@Order(2)
class ProgressStartup implements ApplicationRunner {

    private final ProgressService progress;

    ProgressStartup(ProgressService progress) {
        this.progress = progress;
    }

    @Override
    public void run(ApplicationArguments args) {
        progress.skipSwitchedOffUnit();
    }
}
