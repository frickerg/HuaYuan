package io.mugen.huayuan.hello.greeter;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NihaoController {
    private final Greeter greeter;

    public NihaoController(@Qualifier("chineseGreeter") Greeter greeter) {
        this.greeter = greeter;
    }

    @GetMapping("/api/nihao")
    public String greet(@RequestParam(defaultValue = "世界") String name) {
        return greeter.greet(name);
    }
}
