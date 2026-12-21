package io.mugen.huayuan.desktop;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/**
 * For the Mac app (desktop/): the app starts the server with a pipe as its standard input. When the app ends,
 * even by a crash, the pipe closes and the server shuts down, so it never keeps running without a window.
 */
@Component
@ConditionalOnProperty(name = "huayuan.exit-with-parent", havingValue = "true")
class ParentWatcher implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ParentWatcher.class);

    private final ApplicationContext context;

    ParentWatcher(ApplicationContext context) {
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        Thread watcher = new Thread(() -> {
            try {
                while (System.in.read() != -1) {
                    // the app never writes: only the end of the stream matters
                }
            } catch (IOException ignored) {
                // a broken pipe means the same as the end of the stream
            }
            log.info("The HuaYuan window closed: stopping the server");
            System.exit(SpringApplication.exit(context, () -> 0));
        }, "parent-watcher");
        watcher.setDaemon(true);
        watcher.start();
    }
}
