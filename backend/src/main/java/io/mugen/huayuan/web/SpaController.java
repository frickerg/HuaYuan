package io.mugen.huayuan.web;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the Angular app for every page route (/, /path, /units/3…), so deep links survive a reload.
 * Files (anything with a dot) and /api are handled elsewhere. index.html is never cached.
 */
@Controller
public class SpaController {

    private final Resource index = new ClassPathResource("static/index.html");

    @GetMapping({"/", "/{page:^(?!api$)[^.]*}", "/{page:^(?!api$)[^.]*}/**"})
    public ResponseEntity<Resource> index() {
        if (!index.exists()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noCache()).contentType(MediaType.TEXT_HTML).body(index);
    }
}
