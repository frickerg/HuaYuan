package io.mugen.huayuan.hello.greeter;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WelcomeController {
    private final Greeter greeter;

    public WelcomeController(Greeter greeter) {
        this.greeter = greeter;
    }

    @GetMapping("/api/greetings")
    public String greet(@RequestParam(defaultValue = "World") String name) {
        return greeter.greet(name);
    }
}
