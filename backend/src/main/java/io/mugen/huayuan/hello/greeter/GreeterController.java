package io.mugen.huayuan.hello.greeter;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GreeterController {
    private final List<Greeter> greeters;

    public GreeterController(List<Greeter> greeters) {
        this.greeters = greeters;
    }

    @GetMapping("/api/greeters")
    public List<String> greetAll(@RequestParam(defaultValue = "World") String name) {
        return greeters.stream().map(greeter -> greeter.greet(name)).toList();
    }
}
