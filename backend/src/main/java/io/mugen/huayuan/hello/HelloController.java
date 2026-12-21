package io.mugen.huayuan.hello;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {
    private final GreetingService greetingService;

        public HelloController(GreetingService greetingService) {
            this.greetingService = greetingService;
        }

        @GetMapping("api/hello")
        public Greeting hello(@RequestParam(defaultValue = "World") String name) {
            return new Greeting(greetingService.greet(name));
        }

        public record Greeting(String message) {}

}
